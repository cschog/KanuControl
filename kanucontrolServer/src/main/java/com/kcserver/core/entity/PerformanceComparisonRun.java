package com.kcserver.core.entity;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;
import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name="performance_comparison_run")
@Getter @Setter
public class PerformanceComparisonRun {
    @Id private UUID id;
    @Column(name="created_at",nullable=false) private Instant createdAt;
    @Column(nullable=false,length=16) private String outcome;
    @Column(name="sample_count",nullable=false) private int sampleCount;
    @Column(name="report_json",nullable=false,columnDefinition="text") private String reportJson;
}
