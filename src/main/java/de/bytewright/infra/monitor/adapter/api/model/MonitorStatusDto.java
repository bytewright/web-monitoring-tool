package de.bytewright.infra.monitor.adapter.api.model;

import lombok.Builder;
import lombok.Value;

import java.time.LocalDateTime;
import java.time.ZonedDateTime;

/**
 * Data Transfer Object representing the complete, real-time status
 * of a single monitor for display on the dashboard.
 */
@Value
@Builder
public class MonitorStatusDto {
    String monitorName;
    String monitorType;
    MonitorStatus status;

    // From the latest CheckResult
    ZonedDateTime lastCheckTime;
    long lastResponseTimeMs;
    String lastError;
    int activeAlertCount;

    // Calculated from the MonitorDefinition
    LocalDateTime nextCheckTime;

    // Helper methods for Thymeleaf
    public boolean isUp() {
        return status == MonitorStatus.UP;
    }

    public boolean isDown() {
        return status == MonitorStatus.DOWN;
    }
}