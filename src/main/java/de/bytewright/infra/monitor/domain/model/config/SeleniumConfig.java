package de.bytewright.infra.monitor.domain.model.config;

public record SeleniumConfig(
    String username,
    String password,
    String usernameSelector,
    String passwordSelector,
    String submitSelector,
    String successSelector) {}
