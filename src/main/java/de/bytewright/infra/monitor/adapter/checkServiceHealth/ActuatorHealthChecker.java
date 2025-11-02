package de.bytewright.infra.monitor.adapter.checkServiceHealth;

import com.fasterxml.jackson.databind.JsonNode;
import java.time.Duration;
import java.util.Optional;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.web.reactive.function.client.WebClient;
import de.bytewright.infra.monitor.domain.service.ServiceCheck;

@Slf4j
@Service
public class ActuatorHealthChecker implements ServiceCheck<ActuatorConfig> {

  @Override
  public String getCheckType() {
    return "ACTUATOR_HEALTH";
  }

  @Override
  public Class<ActuatorConfig> getConfigClass() {
    return ActuatorConfig.class;
  }

  @Override
  public CheckResultData executeCheck(ActuatorConfig config) {
    WebClient webClient = WebClient.builder().build();
    try {
      JsonNode healthResponse =
          webClient
              .get()
              .uri(config.url())
              .retrieve()
              .bodyToMono(JsonNode.class)
              .timeout(Duration.ofMillis(config.timeoutMs()))
              .block();

      // Extract main status
      String status =
          Optional.ofNullable(healthResponse)
              .map(json -> json.get("status"))
              .map(JsonNode::asText)
              .orElse("UNKNOWN");

      // Success if status is UP (or configurable)
      boolean success = "UP".equalsIgnoreCase(status);

      // Extract additional info (e.g., from details)
      String information =
          "status=%s; details=%s"
              .formatted(status, healthResponse.toString()); // Log full or key details

      String errorMessage = !success ? "Health status is %s".formatted(status) : null;

      return CheckResultData.builder()
          .success(success)
          .information(information)
          .errorMessage(errorMessage)
          .build();

    } catch (Exception e) {
      log.error("Actuator check failed for {}", config.url(), e);
      return CheckResultData.builder()
          .success(false)
          .information("Actuator check failed with exception.")
          .errorMessage(e.getMessage())
          .build();
    }
  }
}
