package de.bytewright.infra.monitor.domain.service.persistance.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;
import de.bytewright.infra.monitor.domain.model.persistance.model.HourlyAggregate;

import java.util.UUID;

@Repository
public interface HourlyAggregateRepository extends JpaRepository<HourlyAggregate, UUID> {}
