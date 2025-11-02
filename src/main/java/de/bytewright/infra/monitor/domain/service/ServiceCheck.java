package de.bytewright.infra.monitor.domain.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import de.bytewright.infra.monitor.domain.model.AlertSeverity;
import de.bytewright.infra.monitor.domain.model.AlertTimeframe;
import lombok.Builder;
import lombok.NonNull;
import lombok.Singular;
import lombok.SneakyThrows;
import de.bytewright.infra.monitor.domain.model.persistance.model.MonitorDefinition;
import lombok.extern.slf4j.Slf4j;

import java.util.List;
import java.util.Set;

public interface ServiceCheck<CONFIG_CLS> {
  @SneakyThrows
  default boolean validateConfig(MonitorDefinition monitorDefinition, ObjectMapper objectMapper) {
    String configJson = monitorDefinition.getConfig();
    CONFIG_CLS config = objectMapper.readValue(configJson, getConfigClass());
    return doValidateConfig(monitorDefinition, config);
  }

  default boolean doValidateConfig(MonitorDefinition monitorDefinition, CONFIG_CLS config){
    return true;
  }

  String getCheckType();

  @SneakyThrows
  default CheckResultData execute(MonitorDefinition monitorDefinition, ObjectMapper objectMapper) {
    try {
      String configJson = monitorDefinition.getConfig();
      CONFIG_CLS config = objectMapper.readValue(configJson, getConfigClass());
      return executeCheck(config);
    } catch (Exception e) {
      return CheckResultData.builder()
          .success(false)
          .errorMessage("Configuration parsing error: " + e.getMessage())
          .build();
    }
  }

  CheckResultData executeCheck(CONFIG_CLS config);

  Class<CONFIG_CLS> getConfigClass();

  @Builder
  record CheckResultData(
      boolean success,
      String information,
      String errorMessage,
      @NonNull @Singular Set<AlertData> triggeredAlerts) {}

  @Builder
  record AlertData(
      @NonNull String name,
      @NonNull String description,
      // enum: INFO, WARNING, CRITICAL
      @NonNull AlertSeverity alertSeverity,
      // enum: ANY, WORKING_HOURS, OPERATOR_SHIFT_CHANGE
      @NonNull AlertTimeframe alertTimeframe) {}
}
