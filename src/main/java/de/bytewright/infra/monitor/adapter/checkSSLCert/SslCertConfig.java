package de.bytewright.infra.monitor.adapter.checkSSLCert;

import java.util.List;

public record SslCertConfig(String url, List<String> alternativeTlds, int timeoutMs) {}
