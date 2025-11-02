package de.bytewright.infra.monitor.apps;

import java.time.ZonedDateTime;
import java.util.Objects;
import java.util.Set;

import com.fasterxml.jackson.databind.ObjectMapper;
import de.bytewright.infra.monitor.domain.model.persistance.model.OperatorAlert;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import de.bytewright.infra.monitor.domain.model.persistance.model.CheckResult;
import de.bytewright.infra.monitor.domain.model.persistance.model.MonitorDefinition;
import de.bytewright.infra.monitor.domain.service.ServiceCheck;

@Service
@RequiredArgsConstructor
public class CheckExecutor {

  private final Set<ServiceCheck<?>> serviceChecks;
  private final ObjectMapper objectMapper;

  public CheckResult execute(MonitorDefinition monitorDefinition, int attempt) {
    long startTime = System.currentTimeMillis();
    ServiceCheck<?> adapter = null;
    for (var serviceCheck : serviceChecks) {
      String checkType = serviceCheck.getCheckType();
      if (checkType.equalsIgnoreCase(monitorDefinition.getType())) {
        adapter = serviceCheck;
        break;
      }
    }
    Objects.requireNonNull(adapter);
    try {
      var result = adapter.execute(monitorDefinition, objectMapper);
      long responseTime = System.currentTimeMillis() - startTime;
      CheckResult checkResult =
          CheckResult.builder()
              .checkExecutor(adapter.getClass().getSimpleName())
              .monitorDefinition(monitorDefinition)
              .success(result.success())
              .responseTime(responseTime)
              .information(result.information())
              .errorMessage(result.errorMessage())
              .zonedTimestamp(ZonedDateTime.now())
              .attempt(attempt)
              .build();
      for (var triggeredAlert : result.triggeredAlerts()) {
        OperatorAlert alert =
            OperatorAlert.builder()
                .name(triggeredAlert.name())
                .description(triggeredAlert.description())
                .sourceCheck(checkResult)
                .severity(triggeredAlert.alertSeverity())
                .timeframe(triggeredAlert.alertTimeframe())
                .build();
        checkResult.getAlerts().add(alert);
      }
      return checkResult;

    } catch (Exception e) {
      long responseTime = System.currentTimeMillis() - startTime;
      return CheckResult.builder()
          .monitorDefinition(monitorDefinition)
          .success(false)
          .responseTime(responseTime)
          .errorMessage(e.getMessage())
          .zonedTimestamp(ZonedDateTime.now())
          .attempt(attempt)
          .build();
    }
  }
}
