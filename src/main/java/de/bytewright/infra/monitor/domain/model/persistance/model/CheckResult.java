package de.bytewright.infra.monitor.domain.model.persistance.model;

import jakarta.persistence.*;

import java.time.ZonedDateTime;
import java.util.HashSet;
import java.util.Set;
import java.util.UUID;
import lombok.*;

@Entity
@Table(name = "check_results")
@Getter
@Setter
@Builder
@ToString
@NoArgsConstructor
@AllArgsConstructor
public class CheckResult extends BaseEntity {
  @Id
  @GeneratedValue(strategy = GenerationType.UUID)
  @Column(nullable = false, columnDefinition = UUID_GENERATION)
  private UUID id;

  private String checkExecutor;

  private boolean success;

  private long responseTime;

  private String information;

  private String errorMessage;

  private ZonedDateTime zonedTimestamp;

  private int attempt;

  @ManyToOne(cascade = CascadeType.REMOVE, fetch = FetchType.EAGER, optional = false)
  @JoinColumn(nullable = false, updatable = false)
  private MonitorDefinition monitorDefinition;

  @OneToMany(
      mappedBy = "sourceCheck",
      targetEntity = OperatorAlert.class,
      cascade = CascadeType.ALL,
      orphanRemoval = true)
  @ToString.Exclude
  @Setter(AccessLevel.PRIVATE)
  @Builder.Default
  private Set<OperatorAlert> alerts = new HashSet<>();
}
