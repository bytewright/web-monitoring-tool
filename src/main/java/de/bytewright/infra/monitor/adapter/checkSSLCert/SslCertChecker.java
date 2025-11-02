package de.bytewright.infra.monitor.adapter.checkSSLCert;

import java.io.IOException;
import java.net.Socket;
import java.net.URI;
import java.security.cert.X509Certificate;
import java.time.Duration;
import java.time.Instant;
import java.util.Date;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import javax.net.ssl.SSLException;
import javax.net.ssl.SSLSocket;
import javax.net.ssl.SSLSocketFactory;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.ResponseEntity;
import org.springframework.http.client.reactive.ReactorClientHttpConnector;
import org.springframework.stereotype.Service;
import org.springframework.web.reactive.function.client.WebClient;
import org.springframework.web.reactive.function.client.WebClientResponseException;
import reactor.netty.http.client.HttpClient;
import de.bytewright.infra.monitor.domain.service.ServiceCheck;
import de.bytewright.infra.monitor.domain.model.AlertSeverity;
import de.bytewright.infra.monitor.domain.model.AlertTimeframe;

@Slf4j
@Service
@RequiredArgsConstructor
public class SslCertChecker implements ServiceCheck<SslCertConfig> {
  private final SslCertCheckService checkService;

  @Override
  public String getCheckType() {
    return "SSL";
  }

  @Override
  public Class<SslCertConfig> getConfigClass() {
    return SslCertConfig.class;
  }

  @Override
  public CheckResultData executeCheck(SslCertConfig config) {
    return checkService.execute(config);
  }
}
