package de.bytewright.infra.monitor.adapter.checkServiceHealth;

public record ActuatorConfig(String url, int timeoutMs) {}
