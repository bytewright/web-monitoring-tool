package de.bytewright.infra.monitor.domain.service.persistance.repository;

import de.bytewright.infra.monitor.domain.model.persistance.model.MonitorDefinition;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;
import de.bytewright.infra.monitor.domain.model.persistance.model.CheckResult;

import java.util.Optional;
import java.util.UUID;

@Repository
public interface CheckResultRepository extends JpaRepository<CheckResult, UUID> {

    // Query by MonitorDefinition entity
    Optional<CheckResult> findFirstByMonitorDefinitionOrderByZonedTimestampDesc(MonitorDefinition monitorDefinition);

    // Alternative using @Query annotation for more control
    @Query("SELECT cr FROM CheckResult cr WHERE cr.monitorDefinition = :monitorDefinition ORDER BY cr.zonedTimestamp DESC LIMIT 1")
    Optional<CheckResult> findLatestByMonitorDefinition(@Param("monitorDefinition") MonitorDefinition monitorDefinition);

    // Alternative using @Query with ID parameter
    @Query("SELECT cr FROM CheckResult cr WHERE cr.monitorDefinition.id = :monitorDefinitionId ORDER BY cr.zonedTimestamp DESC LIMIT 1")
    Optional<CheckResult> findLatestByMonitorDefinitionId(@Param("monitorDefinitionId") UUID monitorDefinitionId);
}
