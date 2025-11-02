package de.bytewright.infra.monitor.domain.service.persistance.repository;

import de.bytewright.infra.monitor.domain.model.persistance.model.MonitorDefinition;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.UUID;

@Repository
public interface MonitorDefinitionRepository  extends JpaRepository<MonitorDefinition, UUID> {}
