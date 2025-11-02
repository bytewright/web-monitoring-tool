package de.bytewright.infra.monitor.adapter.api;

import de.bytewright.infra.monitor.adapter.api.model.MonitorStatus;
import de.bytewright.infra.monitor.adapter.api.model.MonitorStatusDto;
import de.bytewright.infra.monitor.domain.model.persistance.model.CheckResult;
import de.bytewright.infra.monitor.domain.model.persistance.model.MonitorDefinition;
import de.bytewright.infra.monitor.domain.service.NextCheckTimeService;
import de.bytewright.infra.monitor.domain.service.persistance.repository.CheckResultRepository;
import de.bytewright.infra.monitor.domain.service.persistance.repository.MonitorDefinitionRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class MonitorService {

  private final MonitorDefinitionRepository monitorDefinitionRepository;
  private final CheckResultRepository checkResultRepository;
  private final NextCheckTimeService nextCheckTimeService;

  /**
   * Fetches the status for all configured monitors. This is the primary method used by the
   * DashboardController.
   */
  public List<MonitorStatusDto> getDashboardStatus() {
    List<MonitorDefinition> definitions = monitorDefinitionRepository.findAll();

    return definitions.stream().map(this::buildMonitorStatusDto).collect(Collectors.toList());
  }

  /** Helper method to build a single MonitorStatusDto from a MonitorDefinition. */
  private MonitorStatusDto buildMonitorStatusDto(MonitorDefinition definition) {
    // 1. Get the latest check result
    Optional<CheckResult> latestResultOpt =
        checkResultRepository.findLatestByMonitorDefinition(definition);

    // 2. Calculate the next check time
    LocalDateTime nextCheckTime =
        nextCheckTimeService.calculateNextCheckTime(definition).orElse(null);

    // 3. Build the DTO
    MonitorStatusDto.MonitorStatusDtoBuilder builder =
        MonitorStatusDto.builder()
            .monitorName(definition.getName())
            .monitorType(definition.getType())
            .nextCheckTime(nextCheckTime);

    if (latestResultOpt.isPresent()) {
      // Case 1: A check has run before
      CheckResult latestResult = latestResultOpt.get();
      builder
          .status(latestResult.isSuccess() ? MonitorStatus.UP : MonitorStatus.DOWN)
          .lastCheckTime(latestResult.getZonedTimestamp())
          .lastResponseTimeMs(latestResult.getResponseTime())
          .lastError(latestResult.getErrorMessage())
          .activeAlertCount(latestResult.getAlerts() != null ? latestResult.getAlerts().size() : 0);
    } else {
      // Case 2: This monitor has never run
      builder
          .status(MonitorStatus.UNKNOWN)
          .lastCheckTime(null)
          .lastResponseTimeMs(0)
          .lastError(null)
          .activeAlertCount(0);
    }

    return builder.build();
  }
}
