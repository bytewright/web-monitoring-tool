package de.bytewright.infra.monitor.domain.service;

import de.bytewright.infra.monitor.domain.model.persistance.model.MonitorDefinition;
import lombok.NonNull;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.support.CronExpression;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.util.Optional;

/**
 * Service to calculate the next scheduled check time for monitors based on their cron schedule
 * expression.
 */
@Slf4j
@Service
public class NextCheckTimeService {


  /**
   * Calculates the next check time based on the provided cron schedule.
   *
   * @param monitorDefinition MonitorDefinition with a cron expression string in field 'schedule'
   *     (can be null or invalid)
   * @return The next scheduled check time, or a default time if schedule is null/invalid
   */
  @NonNull
  public Optional<LocalDateTime> calculateNextCheckTime(MonitorDefinition monitorDefinition) {
    String schedule = monitorDefinition.getSchedule();
    if (schedule == null || schedule.trim().isEmpty()) {
      log.debug(
          "Schedule is null or empty, next check time is now");
      return Optional.empty();
    }

    try {
      CronExpression cronExpression = CronExpression.parse(schedule);
      LocalDateTime now = LocalDateTime.now();
      LocalDateTime nextTime = cronExpression.next(now);

      if (nextTime == null) {
        log.warn(
            "Cron expression '{}' returned null for next execution, using now as next check time",
            schedule);
        return Optional.empty();
      }

      log.debug("Calculated next check time: {} for schedule: {}", nextTime, schedule);
      return Optional.of(nextTime);

    } catch (IllegalArgumentException e) {
      log.error(
          "Failed to parse cron expression '{}': {}. Using now as next check time",
          schedule,
          e.getMessage());
      return Optional.empty();
    } catch (Exception e) {
      log.error(
          "Unexpected error calculating next check time for schedule '{}': {}. Using now as next check time",
          schedule,
          e.getMessage(),
          e);
      return Optional.empty();
    }
  }
}
