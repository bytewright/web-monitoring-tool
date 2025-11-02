package de.bytewright.infra.monitor.domain.model;

import lombok.Builder;

@Builder
public record AlertData(
    String name, String description, AlertSeverity alertSeverity, AlertTimeframe alertTimeframe) {}
