package de.bytewright.infra.monitor.adapter.checkSSLCert;

import de.bytewright.infra.monitor.domain.model.AlertSeverity;
import de.bytewright.infra.monitor.domain.model.AlertTimeframe;
import de.bytewright.infra.monitor.domain.service.ServiceCheck.AlertData;
import de.bytewright.infra.monitor.domain.service.ServiceCheck.CheckResultData;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.ResponseEntity;
import org.springframework.http.client.reactive.ReactorClientHttpConnector;
import org.springframework.stereotype.Service;
import org.springframework.web.reactive.function.client.WebClient;
import org.springframework.web.reactive.function.client.WebClientResponseException;
import reactor.netty.http.client.HttpClient;

import javax.net.ssl.SSLException;
import java.io.IOException;
import java.net.Socket;
import java.net.URI;
import java.security.cert.X509Certificate;
import java.time.Duration;
import java.time.Instant;
import java.util.Collection;
import java.util.Date;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Dedicated service to execute the SSL Certificate check logic. Encapsulates network communication,
 * certificate validation, and result formatting.
 */
@Slf4j
@Service
class SslCertCheckService {

  private static final Pattern CN_PATTERN = Pattern.compile("CN=([^,]+)");
  private static final int DAYS_CRITICAL_THRESHOLD = 7;
  private static final int DAYS_WARNING_THRESHOLD = 30;

  public CheckResultData execute(SslCertConfig config) {
    // 1. Execute the low-level check
    SslCertCheckResult result =
        runCheck(config.url(), config.timeoutMs(), config.alternativeTlds());

    // 2. Build the final result using the builder pattern fluently
    CheckResultData.CheckResultDataBuilder builder = CheckResultData.builder();

    boolean success = result.isReachable() && result.isCertificateValid();
    builder.success(success);

    // 3. Set Information/Error message and Alerts
    setInformationAndAlerts(builder, config.url(), result);

    return builder.build();
  }

  private SslCertCheckResult runCheck(String url, int timeoutMs, List<String> expectedTlds) {
    SslCertCheckResult result = new SslCertCheckResult();
    result.setUrl(url);

    try {
      URI uri = URI.create(url);
      String host = uri.getHost();
      int port = uri.getPort() == -1 ? 443 : uri.getPort();

      // Attempt to capture certificate first
      X509Certificate serverCert = captureCertificate(host, port, timeoutMs);

      if (serverCert != null) {
        validateCertificate(serverCert, host, expectedTlds, result);
      } else {
        // If capture fails, it's likely a connection/handshake issue, which the HTTP check will
        // confirm.
        result.setCertificateValid(false);
      }

      // Then make the HTTP request to confirm reachability and full connection
      HttpClient httpClient = HttpClient.create().responseTimeout(Duration.ofMillis(timeoutMs));
      WebClient webClient =
          WebClient.builder().clientConnector(new ReactorClientHttpConnector(httpClient)).build();

      webClient
          .get()
          .uri(url)
          .retrieve()
          .toBodilessEntity()
          .timeout(Duration.ofMillis(timeoutMs))
          .block();

      result.setReachable(true);

    } catch (WebClientResponseException e) {
      // Reachable but returned error status
      result.setReachable(true);
      result.setErrorReason("HTTP " + e.getStatusCode().value() + " error");
    } catch (Exception e) {
      // Check for SSL-related errors first
      Throwable cause = e.getCause();
      while (cause != null) {
        if (cause instanceof SSLException) {
          result.setReachable(false);
          result.setCertificateValid(false);
          result.setCertErrorReason("SSL Error: " + cause.getMessage());
          result.setErrorReason("SSL/Certificate error");
          return result;
        }
        cause = cause.getCause();
      }

      // Generic connection error (DNS, Timeout, Connection Refused)
      result.setReachable(false);
      result.setErrorReason("%s (%s)".formatted(e.getMessage(), e.getClass().getSimpleName()));
    }

    return result;
  }

  /** Builds the information string, sets the final error message, and adds all triggered alerts. */
  private void setInformationAndAlerts(
      CheckResultData.CheckResultDataBuilder builder, String url, SslCertCheckResult result) {

    StringBuilder info = new StringBuilder();
    info.append("Primary: ")
        .append(url)
        .append(" [")
        .append(result.isReachable() ? "UP" : "DOWN")
        .append("]");

    if (result.isReachable()) {
      info.append(" Cert: ").append(result.isCertificateValid() ? "VALID" : "INVALID");
      if (result.getCertExpiryDays() != null) {
        info.append(" (expires in ").append(result.getCertExpiryDays()).append(" days)");
      }
      if (result.getCertIssuer() != null) {
        info.append(" Issuer: ").append(result.getCertIssuer());
      }
    }

    builder.information(info.toString());

    // --- ALERT LOGIC ---
    if (!result.isReachable()) {
      // CRITICAL: URL is unreachable
      String reason = "URL unreachable: " + result.getErrorReason();
      builder.errorMessage(reason);
      builder.triggeredAlert(
          AlertData.builder()
              .name("SERVICE_DOWN")
              .description(reason)
              .alertSeverity(AlertSeverity.CRITICAL)
              .alertTimeframe(AlertTimeframe.ANY)
              .build());

    } else if (!result.isCertificateValid()) {
      // CRITICAL: Certificate security failure (Expired, Mismatch, Wrong Issuer, < 7 days)
      String reason = "Certificate validation failed: " + result.getCertErrorReason();
      builder.errorMessage(reason);
      builder.triggeredAlert(
          AlertData.builder()
              .name("CERT_SECURITY_FAIL")
              .description(result.getCertErrorReason())
              .alertSeverity(AlertSeverity.CRITICAL)
              .alertTimeframe(AlertTimeframe.ANY)
              .build());

    } else if (result.getCertExpiryDays() != null
        && result.getCertExpiryDays() < DAYS_WARNING_THRESHOLD) {
      // WARNING: Certificate expiring soon (>= 7 days and < 30 days)
      builder.triggeredAlert(
          AlertData.builder()
              .name("CERT_EXPIRING_WARNING")
              .description(
                  "Certificate expires in " + result.getCertExpiryDays() + " days. Renewal needed.")
              .alertSeverity(AlertSeverity.WARNING)
              .alertTimeframe(AlertTimeframe.ANY)
              .build());
      // No errorMessage needed, as the check is technically a success.
    }
  }

  // --- PRIVATE CERTIFICATE HANDLER METHODS (for brevity, keeping only the updated core logic) ---

  private X509Certificate captureCertificate(String host, int port, int timeoutMs) {
    if (javax.net.ssl.SSLSocketFactory.getDefault()
        instanceof javax.net.ssl.SSLSocketFactory sslSocketFactory) {
      try (java.net.Socket socket = sslSocketFactory.createSocket(host, port)) {
        if (socket instanceof javax.net.ssl.SSLSocket sslSocket) {
          sslSocket.setSoTimeout(timeoutMs);
          sslSocket.startHandshake();

          java.security.cert.Certificate[] certs = sslSocket.getSession().getPeerCertificates();

          if (certs != null && certs.length > 0 && certs[0] instanceof X509Certificate) {
            return (X509Certificate) certs[0];
          }
        }
      } catch (IOException e) {
        // IOException during socket creation or handshake (e.g., timeout, connection refused)
        throw new RuntimeException(
            "Connection/Handshake error during cert capture: " + e.getMessage(), e);
      } catch (Exception e) {
        log.warn("Failed to capture certificate for {}:{}: {}", host, port, e.getMessage());
      }
    }
    return null;
  }

  private void validateCertificate(
      X509Certificate cert, String host, List<String> expectedTlds, SslCertCheckResult result) {
    try {
      // Check expiry dates
      Date notAfter = cert.getNotAfter();
      Date notBefore = cert.getNotBefore();
      Date now = new Date();

      if (now.before(notBefore)) {
        result.setCertificateValid(false);
        result.setCertErrorReason("Certificate not yet valid (valid from: " + notBefore + ")");
        return;
      }
      if (now.after(notAfter)) {
        result.setCertificateValid(false);
        result.setCertErrorReason("Certificate expired on: " + notAfter);
        return;
      }

      long daysUntilExpiry = Duration.between(Instant.now(), notAfter.toInstant()).toDays();
      result.setCertExpiryDays((int) daysUntilExpiry);

      // CRITICAL: Expiring very soon (< 7 days)
      if (daysUntilExpiry < DAYS_CRITICAL_THRESHOLD) {
        result.setCertificateValid(false);
        result.setCertErrorReason(
            "Certificate expires immediately in " + daysUntilExpiry + " days");
        return;
      }

      // WARNING: Expiring soon (< 30 days), only set reason for INFO display
      if (daysUntilExpiry < DAYS_WARNING_THRESHOLD) {
        result.setCertErrorReason("Certificate expires soon in " + daysUntilExpiry + " days");
      }

      // Extract and validate issuer (MitM protection check)
      String issuerDN = cert.getIssuerX500Principal().getName();
      result.setCertIssuer(extractCommonName(issuerDN));

      if (expectedTlds != null && !expectedTlds.isEmpty()) {
        boolean issuerMatches =
            expectedTlds.stream()
                .anyMatch(
                    expectedTld -> issuerDN.toUpperCase().contains(expectedTld.toUpperCase()));

        if (!issuerMatches) {
          result.setCertificateValid(false);
          result.setCertErrorReason(
              "Certificate issuer '"
                  + result.getCertIssuer()
                  + "' does not match expected providers: "
                  + expectedTlds);
          return;
        }
      }

      // Validate hostname matches certificate
      if (!validateHostnameMatch(cert, host)) {
        result.setCertificateValid(false);
        String subjectDN = cert.getSubjectX500Principal().getName();
        String certCN = extractCommonName(subjectDN);
        result.setCertErrorReason(
            "Hostname '" + host + "' does not match certificate CN: " + certCN);
        return;
      }

      // If no negative validation steps returned, the cert is valid
      result.setCertificateValid(true);

    } catch (Exception e) {
      result.setCertificateValid(false);
      result.setCertErrorReason("Certificate validation error: " + e.getMessage());
      log.error("Certificate validation error", e);
    }
  }

  private boolean validateHostnameMatch(X509Certificate cert, String host) {
    String subjectDN = cert.getSubjectX500Principal().getName();
    String certCN = extractCommonName(subjectDN);

    // 1. Check CN match
    if (hostnameMatches(host, certCN)) {
      return true;
    }

    // 2. Check Subject Alternative Names (SAN)
    try {
      Collection<List<?>> sanCollection = cert.getSubjectAlternativeNames();
      if (sanCollection != null) {
        for (List<?> san : sanCollection) {
          if (san.size() >= 2 && san.get(0).equals(2)) { // Type 2 = DNS name
            String sanHost = (String) san.get(1);
            if (hostnameMatches(host, sanHost)) {
              return true;
            }
          }
        }
      }
    } catch (Exception e) {
      log.debug("Error reading SAN: {}", e.getMessage());
    }

    return false;
  }

  private String extractCommonName(String dn) {
    Matcher matcher = CN_PATTERN.matcher(dn);
    if (matcher.find()) {
      return matcher.group(1).trim();
    }
    return dn;
  }

  private boolean hostnameMatches(String hostname, String certName) {
    if (hostname == null || certName == null) {
      return false;
    }

    // Exact match
    if (hostname.equalsIgnoreCase(certName)) {
      return true;
    }

    // Wildcard match (*.example.com matches sub.example.com)
    if (certName.startsWith("*.")) {
      String certDomain = certName.substring(2);
      int firstDot = hostname.indexOf('.');
      if (firstDot > 0) {
        String hostDomain = hostname.substring(firstDot + 1);
        return hostDomain.equalsIgnoreCase(certDomain);
      }
    }

    return false;
  }
}
