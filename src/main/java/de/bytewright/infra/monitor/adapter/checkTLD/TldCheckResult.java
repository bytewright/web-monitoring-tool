package de.bytewright.infra.monitor.adapter.checkTLD;

import lombok.Data;

@Data
class TldCheckResult {
  private String url;
  private boolean reachable = false;
  private int statusCode = -1;
  private boolean certificateValid = true;
  private Integer certExpiryDays;
  private String certErrorReason;
  private String errorReason;
}
