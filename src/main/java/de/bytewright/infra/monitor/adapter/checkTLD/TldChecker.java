package de.bytewright.infra.monitor.adapter.checkTLD;

import java.net.URI;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;

import lombok.extern.slf4j.Slf4j;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Service;
import org.springframework.web.reactive.function.client.WebClient;
import org.springframework.web.reactive.function.client.WebClientResponseException;
import de.bytewright.infra.monitor.domain.service.ServiceCheck;

@Slf4j
@Service
public class TldChecker implements ServiceCheck<TldConfig> {

  @Override
  public String getCheckType() {
    return "TLD";
  }

  @Override
  public Class<TldConfig> getConfigClass() {
    return TldConfig.class;
  }

  @Override
  public CheckResultData executeCheck(TldConfig config) {
    String primaryUrl = config.url();
    List<String> alternativeTlds =
        config.alternativeTlds() != null ? config.alternativeTlds() : List.of();

    // Check primary URL
    TldCheckResult primaryResult = checkUrl(primaryUrl, config.timeoutMs());

    // Check alternative TLDs if primary fails
    List<TldCheckResult> alternativeResults = new ArrayList<>();
    if (!primaryResult.isReachable() && !alternativeTlds.isEmpty()) {
      for (String altUrl : alternativeTlds) {
        alternativeResults.add(checkUrl(altUrl, config.timeoutMs()));
      }
    }

    // Build result
    boolean success = primaryResult.isReachable() && primaryResult.isCertificateValid();
    StringBuilder information = new StringBuilder();
    StringBuilder errorMessage = new StringBuilder();

    // Primary URL info
    information
        .append("Primary: ")
        .append(primaryUrl)
        .append(" [")
        .append(primaryResult.isReachable() ? "UP" : "DOWN")
        .append("]");

    if (primaryResult.isReachable()) {
      information
          .append(" Cert: ")
          .append(primaryResult.isCertificateValid() ? "VALID" : "INVALID");
      if (primaryResult.getCertExpiryDays() != null) {
        information
            .append(" (expires in ")
            .append(primaryResult.getCertExpiryDays())
            .append(" days)");
      }
    }

    // Alternative TLDs info
    if (!alternativeResults.isEmpty()) {
      long reachableAlternatives =
          alternativeResults.stream().filter(TldCheckResult::isReachable).count();
      information
          .append(" | Alternatives: ")
          .append(reachableAlternatives)
          .append("/")
          .append(alternativeResults.size())
          .append(" UP");
    }

    // Error messages
    if (!success) {
      if (!primaryResult.isReachable()) {
        errorMessage.append("Primary URL unreachable: ").append(primaryResult.getErrorReason());

        // Check if it's provider-specific
        if (!alternativeResults.isEmpty()) {
          boolean allAlternativesFailed =
              alternativeResults.stream().noneMatch(TldCheckResult::isReachable);
          if (allAlternativesFailed) {
            errorMessage.append(" | All alternative TLDs also down - likely provider issue");
          } else {
            errorMessage.append(" | Some alternatives are UP - likely domain-specific issue");
          }
        }
      } else if (!primaryResult.isCertificateValid()) {
        errorMessage
            .append("Certificate validation failed: ")
            .append(primaryResult.getCertErrorReason());
      }
    }

    return CheckResultData.builder()
        .success(success)
        .information(information.toString())
        .errorMessage(!errorMessage.isEmpty() ? errorMessage.toString() : null)
        .build();
  }

  private TldCheckResult checkUrl(String url, int timeoutMs) {
    URI uri = URI.create(url);
    TldCheckResult result = new TldCheckResult();
    result.setUrl(uri.toString());

    try {
      WebClient webClient = WebClient.builder().build();
      ResponseEntity<Void> response =
          webClient
              .get()
              .uri(uri)
              .retrieve()
              .toBodilessEntity()
              .timeout(Duration.ofMillis(timeoutMs))
              .block();

      result.setReachable(true);
      result.setStatusCode(response != null ? response.getStatusCode().value() : 200);
    } catch (WebClientResponseException e) {
      // URL is reachable but returned error status
      result.setReachable(true);
      result.setStatusCode(e.getStatusCode().value());
      result.setErrorReason("HTTP " + e.getStatusCode().value());
    } catch (Exception e) {
      result.setReachable(false);
      result.setErrorReason(e.getClass().getSimpleName() + ": " + e.getMessage());
    }
    return result;
  }
}
