package de.bytewright.infra.monitor.apps;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.dataformat.yaml.YAMLFactory;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.*;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.core.io.ByteArrayResource;
import org.springframework.core.io.ResourceLoader;
import de.bytewright.infra.monitor.domain.model.config.HttpConfig;
import de.bytewright.infra.monitor.domain.model.persistance.model.MonitorDefinition;
import de.bytewright.infra.monitor.domain.service.ServiceCheck;
import de.bytewright.infra.monitor.domain.service.persistance.repository.MonitorRepository;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.*;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class MonitorDefinitionLoaderTest {

  @Mock private MonitorRepository monitorRepository;

  @Mock private ResourceLoader resourceLoader;

  @Spy private Set<ServiceCheck<?>> serviceChecks = new HashSet<>();

  @InjectMocks private MonitorDefinitionLoader loader;

  @Spy private final ObjectMapper yamlObjectMapper = new ObjectMapper(new YAMLFactory());

  @BeforeEach
  void setUp() {
    serviceChecks.addAll(Set.of(new MockHttpServiceCheck(), new MockKeycloakServiceCheck()));
  }

  @Test
  void loadDefinitions_success_shouldPersistValidMonitors() throws IOException {
    // Arrange
    // Mock the ResourceLoader to return the test content
    String ymlContent =
        Files.readString(Path.of("src/test/resources/testMonitors/monitors-full.yml"));
    when(resourceLoader.getResource(any()))
        .thenReturn(new ByteArrayResource(ymlContent.getBytes()));

    ArgumentCaptor<List<MonitorDefinition>> captor = ArgumentCaptor.captor();
    when(monitorRepository.saveAll(captor.capture()))
        .thenAnswer(
            invocation -> {
              Iterable<MonitorDefinition> arg = invocation.getArgument(0);
              return new ArrayList<>((Collection<MonitorDefinition>) arg);
            });

    // Act
    loader.loadDefinitions();

    // Assert
    // Verify that saveAll was called exactly once
    verify(monitorRepository, times(1)).saveAll(any());

    List<MonitorDefinition> savedMonitors = captor.getValue();
    // Only 2 of the 4 definitions are valid (HTTP and KEYCLOAK with correct config)
    assertThat(savedMonitors).hasSize(3);

    // Verify the first (HTTP) monitor
    MonitorDefinition httpMonitor = savedMonitors.getFirst();
    assertThat(httpMonitor.getName()).isEqualTo("Production API");
    assertThat(httpMonitor.getType()).isEqualTo("HTTP");
    assertThat(httpMonitor.getRetries()).isEqualTo(3);
    assertThat(httpMonitor.getRetryDelayMs()).isEqualTo(2222);
    assertThat(httpMonitor.getTimeoutMs()).isEqualTo(5555);

    // Verify the configJson contains the correct, re-serialized JSON (or YAML, but JSON is typical
    // for DB)
    assertThat(httpMonitor.getConfig()).contains("\"url\":\"https://api.example.com/health\"");
    assertThat(httpMonitor.getConfig()).contains("\"expectedStatus\":200");

    // Verify the second (KEYCLOAK) monitor
    MonitorDefinition keycloakMonitor = savedMonitors.getLast();
    assertThat(keycloakMonitor.getName()).isEqualTo("Keycloak Auth");
    assertThat(keycloakMonitor.getType()).isEqualTo("KEYCLOAK");
    assertThat(keycloakMonitor.getTimeoutMs())
        .withFailMessage("Timeout should have been set to default, as its not in the yml!")
        .isEqualTo(MonitorDefinition.DEFAULT_TIMEOUT_MS);
    assertThat(keycloakMonitor.getConfig())
        .contains("\"url\":\"https://keycloak.example.com/realms/myrealm\"");
  }

  @Test
  void loadDefinitions_invalidYAMLFormat_shouldSkipPersistence() throws IOException {
    // Arrange
    String INVALID_YML_CONTENT = "monitors: - name: \"Bad Yaml\""; // Malformed YAML
    when(resourceLoader.getResource(any()))
        .thenReturn(new ByteArrayResource(INVALID_YML_CONTENT.getBytes()));

    // Act
    loader.loadDefinitions();

    // Assert
    // Verify that saveAll was never called due to parsing failure
    verify(monitorRepository, never()).saveAll(any());
  }

  // Placeholder for a non-HTTP config class, as mentioned in monitors.yml
  record KeycloakConfig(String url, Long timeout, Integer retries, Long retryDelay) {}

  // A mock implementation of a specific ServiceCheck (e.g., for HTTP)
  static class MockHttpServiceCheck implements ServiceCheck<HttpConfig> {
    @Override
    public String getCheckType() {
      return "HTTP";
    }

    @Override
    public CheckResultData executeCheck(HttpConfig config) {
      return null;
    }

    @Override
    public Class<HttpConfig> getConfigClass() {
      return HttpConfig.class;
    }
  }

  // A mock implementation of another specific ServiceCheck (e.g., for KEYCLOAK)
  static class MockKeycloakServiceCheck implements ServiceCheck<KeycloakConfig> {
    @Override
    public String getCheckType() {
      return "KEYCLOAK";
    }

    @Override
    public Class<KeycloakConfig> getConfigClass() {
      return KeycloakConfig.class;
    }

    @Override
    public CheckResultData executeCheck(KeycloakConfig config) {
      return null;
    }
  }
}
