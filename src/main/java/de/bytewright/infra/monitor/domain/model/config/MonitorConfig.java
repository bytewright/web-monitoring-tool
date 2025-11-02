package de.bytewright.infra.monitor.domain.model.config;

import java.util.List;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Configuration;
import de.bytewright.infra.monitor.domain.model.persistance.model.MonitorDefinition;

@Configuration
@EnableConfigurationProperties({MonitorConfig.RetentionProperties.class})
public class MonitorConfig {
    @ConfigurationProperties(prefix = "monitoring.retention")
    public record RetentionProperties(
            int detailedDays,
            int hourlyDays,
            int dailyDays
    ){}

    @ConfigurationProperties("monitors")
    public record MonitorsProperties (List<MonitorDefinition> monitors) {
    }

}
