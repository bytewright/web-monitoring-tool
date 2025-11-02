package de.bytewright.infra.monitor.apps;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

import de.bytewright.infra.monitor.domain.service.NextCheckTimeService;
import lombok.NonNull;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import de.bytewright.infra.monitor.domain.model.persistance.model.CheckResult;
import de.bytewright.infra.monitor.domain.model.persistance.model.MonitorDefinition;
import de.bytewright.infra.monitor.domain.service.persistance.repository.CheckResultRepository;
import de.bytewright.infra.monitor.domain.service.persistance.repository.MonitorRepository;

@Slf4j
@Service
@RequiredArgsConstructor
public class MonitorScheduler {
  private final CheckResultRepository checkResultRepo;
  private final MonitorRepository monitorRepo;
  private final CheckExecutor checkExecutor;
  private final NextCheckTimeService nextCheckTimeService;

  @Scheduled(fixedDelay = 60000)
  public void executeScheduledMonitors() {
    LocalDateTime now = LocalDateTime.now();
    List<MonitorDefinition> monitors = monitorRepo.findAll();

    for (MonitorDefinition monitor : monitors) {
      try {
        Optional<CheckResult> latest = checkResultRepo.findLatestByMonitorDefinition(monitor);
        Optional<LocalDateTime> nextRun = nextCheckTimeService.calculateNextCheckTime(monitor);
        if (latest.isEmpty()
            || nextRun.isPresent() && nextRun.get().isBefore(now.plusSeconds(60))) {
          log.info("Executing monitor: {}", monitor.getName());
          executeWithRetry(monitor);
        }
      } catch (Exception e) {
        log.error("Failed to schedule monitor {}", monitor.getName(), e);
      }
    }
  }

  private void executeWithRetry(MonitorDefinition monitor) {
    for (int attempt = 1; attempt <= monitor.getRetries(); attempt++) {
      try {
        CheckResult result = checkExecutor.execute(monitor, attempt);
        checkResultRepo.save(result);

        if (result.isSuccess()) {
          log.info("✓ {} succeeded (attempt {})", monitor.getName(), attempt);
          break;
        } else {
          log.warn(
              "✗ {} failed (attempt {}/{}, by {}): {}",
              monitor.getName(),
              attempt,
              monitor.getRetries(),
              result.getCheckExecutor(),
              result.getErrorMessage());
          if (attempt < monitor.getRetries()) {
            Thread.sleep(monitor.getRetryDelayMs());
          }
        }
      } catch (InterruptedException e) {
        Thread.currentThread().interrupt();
        log.warn("Retry sleep interrupted for monitor {}", monitor.getName());
        break;
      } catch (Exception e) {
        log.error("Uncaught exception when executing check: {}", monitor, e);
        return;
      }
    }
  }
}
