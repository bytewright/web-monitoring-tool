package de.bytewright.infra.monitor.domain.model.persistance.model;

import jakarta.persistence.*;
import lombok.*;

import java.util.HashSet;
import java.util.Set;
import java.util.UUID;

@Entity
@Table(name = "monitor_definitions")
@Getter
@Setter
@Builder
@ToString
@NoArgsConstructor
@AllArgsConstructor
public class MonitorDefinition extends BaseEntity {
  public static final int DEFAULT_TIMEOUT_MS = 3000;

  @Id
  @GeneratedValue(strategy = GenerationType.UUID)
  @Column(nullable = false, columnDefinition = UUID_GENERATION)
  private UUID id;

  @Column(nullable = false, columnDefinition = TEXT_COL)
  private String name;

  @Column(nullable = false)
  private String type;

  @Column(nullable = false)
  private String schedule;

  @Builder.Default private int retries = 0;
  @Builder.Default private int retryDelayMs = 1000;
  @Builder.Default private int timeoutMs = DEFAULT_TIMEOUT_MS;

  @Column(nullable = false, columnDefinition = TEXT_COL)
  private String config;

  @OneToMany(mappedBy = "monitorDefinition")
  @Builder.Default
  @Setter(AccessLevel.PRIVATE)
  @ToString.Exclude
  private Set<CheckResult> checkResults = new HashSet<>();
}
