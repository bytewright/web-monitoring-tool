package de.bytewright.infra.monitor.domain.model.persistance.model;

import de.bytewright.infra.monitor.domain.model.AlertSeverity;
import de.bytewright.infra.monitor.domain.model.AlertTimeframe;
import jakarta.persistence.*;
import java.util.UUID;
import lombok.*;

@Entity
@Table(name = "operator_alerts")
@Getter
@Setter
@Builder
@ToString
@NoArgsConstructor
@AllArgsConstructor
public class OperatorAlert extends BaseEntity {
  @Id
  @GeneratedValue(strategy = GenerationType.UUID)
  @Column(nullable = false, columnDefinition = UUID_GENERATION)
  private UUID id;

  @Column(nullable = false, columnDefinition = TEXT_COL)
  private String name;

  @Column(nullable = false, columnDefinition = TEXT_COL)
  private String description;

  @Column(nullable = false)
  @Enumerated(EnumType.STRING)
  private AlertSeverity severity;

  @Column(nullable = false)
  @Enumerated(EnumType.STRING)
  private AlertTimeframe timeframe;

  @ManyToOne(optional = false)
  @JoinColumn(name = "source_check_id", nullable = false, updatable = false)
  private CheckResult sourceCheck;
}
