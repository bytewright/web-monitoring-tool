package de.bytewright.infra.monitor.adapter.checkHTTP;

import java.net.URI;
import java.net.URISyntaxException;
import java.net.UnknownHostException;
import java.time.Duration;
import java.util.List;
import java.util.Optional;

import de.bytewright.infra.monitor.domain.model.persistance.model.MonitorDefinition;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Service;
import org.springframework.web.reactive.function.client.WebClient;
import org.springframework.web.reactive.function.client.WebClientRequestException;
import org.springframework.web.reactive.function.client.WebClientResponseException;
import de.bytewright.infra.monitor.domain.model.config.HttpConfig;
import de.bytewright.infra.monitor.domain.service.ServiceCheck;

@Slf4j
@Service
public class HttpChecker implements ServiceCheck<HttpConfig> {

  private static final Duration DEFAULT_TIMEOUT = Duration.ofSeconds(5);
  private static final List<Integer> DEFAULT_EXPECTED_STATUS = List.of(200);

  @Override
  public boolean doValidateConfig(MonitorDefinition monitorDefinition, HttpConfig config) {
    if (config == null) {
      log.error("HTTP monitor '{}': Configuration is null", monitorDefinition.getName());
      return false;
    }

    if (config.url() == null || config.url().trim().isEmpty()) {
      log.error("HTTP monitor '{}': URL is required", monitorDefinition.getName());
      return false;
    }

    String url = config.url().trim();
    if (!url.startsWith("http://") && !url.startsWith("https://")) {
      log.error(
          "HTTP monitor '{}': URL must start with http:// or https://",
          monitorDefinition.getName());
      return false;
    }

    // Validate URL can be parsed
    try {
      URI uri = new URI(url);
      if (uri.getHost() == null || uri.getHost().isEmpty()) {
        log.error("HTTP monitor '{}': URL must contain a valid host", monitorDefinition.getName());
        return false;
      }
    } catch (URISyntaxException e) {
      log.error(
          "HTTP monitor '{}': Malformed URL - {}", monitorDefinition.getName(), e.getReason());
      return false;
    }

    // Validate timeout if provided
    if (config.timeout() != null && config.timeout() <= 0) {
      log.error("HTTP monitor '{}': Timeout must be greater than 0", monitorDefinition.getName());
      return false;
    }

    // Validate expected status codes if provided
    if (config.expectedStatus() != null) {
      if (config.expectedStatus().isEmpty()) {
        log.error(
            "HTTP monitor '{}': Expected status list cannot be empty", monitorDefinition.getName());
        return false;
      }

      for (Integer status : config.expectedStatus()) {
        if (status == null || status < 100 || status > 599) {
          log.error(
              "HTTP monitor '{}': Invalid HTTP status code: {} (must be between 100-599)",
              monitorDefinition.getName(),
              status);
          return false;
        }
      }
    }

    return true;
  }

  @Override
  public String getCheckType() {
    return "HTTP";
  }

  @Override
  public CheckResultData executeCheck(HttpConfig config) {
    try {
      URI uri = new URI(config.url());
      Duration timeout =
          Optional.ofNullable(config.timeout()).map(Duration::ofMillis).orElse(DEFAULT_TIMEOUT);

      List<Integer> expectedStatuses =
          Optional.ofNullable(config.expectedStatus())
              .filter(list -> !list.isEmpty())
              .orElse(DEFAULT_EXPECTED_STATUS);

      WebClient webClient = WebClient.builder().build();

      ResponseEntity<Void> response =
          webClient.get().uri(uri).retrieve().toBodilessEntity().timeout(timeout).block();

      int statusCode =
          Optional.ofNullable(response)
              .map(ResponseEntity::getStatusCode)
              .map(HttpStatusCode::value)
              .orElse(-1);

      boolean success = expectedStatuses.contains(statusCode);
      String errorMessage =
          success
              ? null
              : String.format(
                  "Expected status %s, got %d",
                  formatExpectedStatuses(expectedStatuses), statusCode);

      return CheckResultData.builder()
          .success(success)
          .information("statusCode=%d".formatted(statusCode))
          .errorMessage(errorMessage)
          .build();

    } catch (WebClientResponseException e) {
      // HTTP error responses (4xx, 5xx)
      int statusCode = e.getStatusCode().value();
      List<Integer> expectedStatuses =
          Optional.ofNullable(config.expectedStatus())
              .filter(list -> !list.isEmpty())
              .orElse(DEFAULT_EXPECTED_STATUS);

      boolean success = expectedStatuses.contains(statusCode);
      String errorMessage =
          success
              ? null
              : String.format(
                  "Expected status %s, got %d",
                  formatExpectedStatuses(expectedStatuses), statusCode);

      return CheckResultData.builder()
          .success(success)
          .information("statusCode=%d".formatted(statusCode))
          .errorMessage(errorMessage)
          .build();

    } catch (WebClientRequestException e) {
      // Network-level errors (DNS, connection, etc.)
      return handleRequestException(e, config);

    } catch (URISyntaxException e) {
      return CheckResultData.builder()
          .success(false)
          .errorMessage("Invalid URL format: " + e.getMessage())
          .build();

    } catch (Exception e) {
      log.error("Unexpected error during HTTP check for URL: {}", config.url(), e);
      return CheckResultData.builder()
          .success(false)
          .errorMessage(
              "Unexpected error: " + e.getClass().getSimpleName() + " - " + e.getMessage())
          .build();
    }
  }

  private CheckResultData handleRequestException(WebClientRequestException e, HttpConfig config) {
    Throwable rootCause = getRootCause(e);
    String errorMessage;

    if (rootCause instanceof UnknownHostException) {
      errorMessage =
          String.format(
              "DNS resolution failed for '%s': Host not found", extractHostFromUrl(config.url()));
    } else if (rootCause instanceof java.net.ConnectException) {
      errorMessage =
          String.format(
              "Connection refused to '%s': Service may be down or unreachable",
              extractHostFromUrl(config.url()));
    } else if (rootCause instanceof java.net.SocketTimeoutException) {
      errorMessage =
          String.format(
              "Connection timeout to '%s': Host not responding", extractHostFromUrl(config.url()));
    } else if (rootCause instanceof javax.net.ssl.SSLHandshakeException) {
      errorMessage =
          String.format(
              "SSL/TLS handshake failed for '%s': %s",
              extractHostFromUrl(config.url()), rootCause.getMessage());
    } else {
      errorMessage =
          String.format(
              "Network error connecting to '%s': %s",
              extractHostFromUrl(config.url()),
              rootCause.getMessage() != null
                  ? rootCause.getMessage()
                  : rootCause.getClass().getSimpleName());
    }

    return CheckResultData.builder().success(false).errorMessage(errorMessage).build();
  }

  private Throwable getRootCause(Throwable throwable) {
    Throwable cause = throwable;
    while (cause.getCause() != null && cause.getCause() != cause) {
      cause = cause.getCause();
    }
    return cause;
  }

  private String extractHostFromUrl(String url) {
    try {
      URI uri = new URI(url);
      return uri.getHost();
    } catch (URISyntaxException e) {
      return url;
    }
  }

  private String formatExpectedStatuses(List<Integer> statuses) {
    if (statuses.size() == 1) {
      return statuses.get(0).toString();
    }
    return statuses.toString();
  }

  @Override
  public Class<HttpConfig> getConfigClass() {
    return HttpConfig.class;
  }

  private record ValidationResult(boolean isValid, String errorMessage) {}
}
