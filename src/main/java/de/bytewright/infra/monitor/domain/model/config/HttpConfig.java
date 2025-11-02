package de.bytewright.infra.monitor.domain.model.config;

import java.util.List;

public record HttpConfig(
        String url,
        Long timeout,
        List<Integer> expectedStatus,
        Integer retries,
        Long retryDelay) {}