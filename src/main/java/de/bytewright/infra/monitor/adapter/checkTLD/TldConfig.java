package de.bytewright.infra.monitor.adapter.checkTLD;

import java.util.List;

public record TldConfig(String url, List<String> alternativeTlds, int timeoutMs) {}
