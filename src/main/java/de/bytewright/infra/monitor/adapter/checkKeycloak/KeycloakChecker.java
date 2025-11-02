package de.bytewright.infra.monitor.adapter.checkKeycloak;

import org.springframework.stereotype.Service;
import de.bytewright.infra.monitor.domain.service.ServiceCheck;

@Service
public class KeycloakChecker implements ServiceCheck<KeycloakCheckConfig> {
  @Override
  public String getCheckType() {
    return "keycloak";
  }

  @Override
  public CheckResultData executeCheck(KeycloakCheckConfig config) {
    return CheckResultData.builder().build();
  }

  @Override
  public Class<KeycloakCheckConfig> getConfigClass() {
    return KeycloakCheckConfig.class;
  }
}
