package de.bytewright.infra.monitor.domain.model.persistance.model;

import jakarta.persistence.*;
import lombok.*;

import java.time.ZonedDateTime;
import java.util.UUID;

@Entity
@Table(name = "hourly_aggregates")
@Getter
@Setter
@Builder
@ToString
@NoArgsConstructor
@AllArgsConstructor
public class HourlyAggregate extends BaseEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    @Column(nullable = false, columnDefinition = UUID_GENERATION)
    private UUID id;

    private String monitorName;

    private ZonedDateTime zonedTimestamp;

    private int successCount;

    private int failureCount;

    private long avgResponseTime;

    private long maxResponseTime;

    private long minResponseTime;
}
