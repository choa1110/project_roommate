package com.hyun.project_roommate.repository;

import com.hyun.project_roommate.domain.SafetyReport;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;

public interface SafetyReportRepository extends JpaRepository<SafetyReport, Long> {
    List<SafetyReport> findTop50ByReviewedAtIsNullOrderByIdAsc();
    boolean existsByReporterIdAndKindAndResourceIdAndReviewedAtIsNull(Long reporter, SafetyReport.Kind kind, Long resource);
    long countByReporterIdAndCreatedAtAfter(Long reporter, java.time.LocalDateTime since);
}
