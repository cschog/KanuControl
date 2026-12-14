package com.kcserver.core.repository;
import com.kcserver.core.entity.PerformanceComparisonRun;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.domain.Pageable;
import java.util.List;
import java.util.UUID;
public interface PerformanceComparisonRunRepository extends JpaRepository<PerformanceComparisonRun,UUID> {
    List<PerformanceComparisonRun> findAllByOrderByCreatedAtDesc(Pageable pageable);
}
