package de.bytewright.infra.monitor.apps;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.dataformat.yaml.YAMLFactory;
import jakarta.transaction.Transactional;
import lombok.Data;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.event.ContextRefreshedEvent;
import org.springframework.context.event.EventListener;
import org.springframework.core.io.Resource;
import org.springframework.core.io.ResourceLoader;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Service;
import de.bytewright.infra.monitor.domain.model.persistance.model.MonitorDefinition;
import de.bytewright.infra.monitor.domain.service.ServiceCheck;
import de.bytewright.infra.monitor.domain.service.persistance.repository.MonitorRepository;

import java.io.IOException;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;

@Slf4j
@Service
@RequiredArgsConstructor
public class MonitorDefinitionLoader {
  private final ObjectMapper objectMapper;
  private final MonitorRepository monitorRepository;
  private final Set<ServiceCheck<?>> serviceChecks;
  private final ResourceLoader resourceLoader;

  /**
   * Make the path configurable, defaulting to 'classpath:monitors.yml'. Can be overridden via
   * application.yml/properties using 'app.monitor.definition-file'.
   */
  @Value("${app.monitor.definition-file:classpath:monitors.yml}")
  private String monitorDefinitionsPath;

  @Data
  public static class MonitorDefinitionConfig {
    private String name;
    private String type;
    private String schedule;
    private Integer retries;
    private Integer retryDelayMs;
    private Integer timeoutMs;
    private Object config;
  }

  @Data
  public static class MonitorsWrapper {
    private List<MonitorDefinitionConfig> monitors;
  }

  @Async
  @EventListener
  @Transactional
  public void onApplicationEvent(ContextRefreshedEvent event) {
    // Check to ensure the context is the root context to prevent duplicate loading
    if (event.getApplicationContext().getParent() == null) {
      log.info("Loading all monitor definitions from resources into db...");
      loadDefinitions();
    }
  }

  void loadDefinitions() {
    // 1. Load the configurable YAML file
    Resource resource = resourceLoader.getResource(monitorDefinitionsPath);

    if (!resource.exists()) {
      log.warn("Monitor definition file not found at: {}. Skipping load.", monitorDefinitionsPath);
      // todo throw exception
      return;
    }
    ObjectMapper yamlObjectMapper = new ObjectMapper(new YAMLFactory());

    try {
      // 2. Deserialize the root structure from YAML
      MonitorsWrapper wrapper =
          yamlObjectMapper.readValue(resource.getInputStream(), MonitorsWrapper.class);

      // 3. Process, validate, and convert each monitor definition
      List<MonitorDefinition> monitorDefinitions =
          wrapper.getMonitors().stream()
              .map(this::processMonitorConfig)
              .filter(Optional::isPresent)
              .map(Optional::get)
              .collect(Collectors.toList());

      // 4. Persist the valid definitions
      log.info(
          "Created {} monitor definitions from config, storing in db...",
          monitorDefinitions.size());
      ObjectMapper jsonObjectMapper = new ObjectMapper();
      for (MonitorDefinition definition : monitorDefinitions) {
        var checkService = findCheckService(definition.getType()).orElseThrow();
        if (!checkService.validateConfig(definition, jsonObjectMapper)) {
          throw new IllegalArgumentException(
              "Config for monitor %s contains errors, validation failed."
                  .formatted(definition.getName()));
        }
      }

      monitorRepository.saveAll(monitorDefinitions);
      log.info("Monitor definitions loaded successfully.");

    } catch (IOException e) {
      log.error("Failed to load or parse monitor definition file: {}", monitorDefinitionsPath, e);
    }
  }

  private Optional<MonitorDefinition> processMonitorConfig(MonitorDefinitionConfig config) {
    // 1. Find the correct ServiceCheck implementation
    var checkService = findCheckService(config.getType());

    if (checkService.isEmpty()) {
      log.error(
          "Skipping monitor '{}': No ServiceCheck implementation found for type '{}'.",
          config.getName(),
          config.getType());
      // todo exception
      return Optional.empty();
    }

    ServiceCheck<?> serviceCheck = checkService.get();
    Class<?> configClass = serviceCheck.getConfigClass();

    try {
      // 2. Validate/parse the raw config (LinkedHashMap) into the specific config class
      // The objectMapper (which is configured for YAML/JSON) can convert the Map (Object)
      // to the target config class.
      Object specificConfig = objectMapper.convertValue(config.getConfig(), configClass);
      ObjectMapper jsonObjectMapper = new ObjectMapper();
      // 3. Build the persistent entity (assuming MonitorDefinition has a configJson field)
      var builder =
          MonitorDefinition.builder()
              .name(config.getName())
              .type(config.getType())
              // Re-serialize the specific config object to JSON String for persistence in DB
              .config(jsonObjectMapper.writeValueAsString(specificConfig));

      if (config.getSchedule() != null) {
        builder.schedule(config.getSchedule());
      }
      if (config.getRetries() != null) {
        builder.retries(config.getRetries());
      }
      if (config.getRetryDelayMs() != null) {
        builder.retryDelayMs(config.getRetryDelayMs());
      }
      if (config.getTimeoutMs() != null) {
        builder.timeoutMs(config.getTimeoutMs());
      }
      return Optional.of(builder.build());
    } catch (Exception e) {
      log.error(
          "Skipping monitor '{}': Failed to parse config for type '{}' into class {}. Error: {}",
          config.getName(),
          config.getType(),
          configClass.getName(),
          e.getMessage());
      return Optional.empty();
    }
  }

  private Optional<ServiceCheck<?>> findCheckService(String type) {
    return serviceChecks.stream().filter(sc -> sc.getCheckType().equalsIgnoreCase(type)).findAny();
  }
}
