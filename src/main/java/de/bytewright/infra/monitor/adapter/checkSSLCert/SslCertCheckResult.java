package de.bytewright.infra.monitor.adapter.checkSSLCert;

import lombok.Data;

@Data
class SslCertCheckResult {
  private String url;
  private boolean reachable = false;
  private int statusCode = -1;
  private boolean certificateValid = true;
  private Integer certExpiryDays;
  private String certErrorReason;
  private String errorReason;
  private String certIssuer;
}
