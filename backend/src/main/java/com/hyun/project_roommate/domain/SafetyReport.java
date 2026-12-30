package com.hyun.project_roommate.domain;

import jakarta.persistence.*;
import lombok.*;
import java.time.LocalDateTime;

@Entity @Getter @NoArgsConstructor
public class SafetyReport {
    public enum Kind { HOUSE, ROOMMATE, FREE, CHAT }
    public enum Reason { SPAM, FRAUD, HARASSMENT, OTHER }

    @Id @GeneratedValue(strategy=GenerationType.IDENTITY)
    private Long id;
    private Long reporterId;
    private Long subjectId;
    @Enumerated(EnumType.STRING) @Column(length=32) private Kind kind;
    private Long resourceId;
    @Enumerated(EnumType.STRING) @Column(length=32) private Reason reason;
    private LocalDateTime createdAt;
    private LocalDateTime reviewedAt;
    private Long reviewerId;

    public SafetyReport(Long reporter, Long subject, Kind type, Long resource, Reason category) {
        reporterId = reporter;
        subjectId = subject;
        kind = type;
        resourceId = resource;
        reason = category;
        createdAt = LocalDateTime.now(java.time.ZoneOffset.UTC);
    }

    public void review(Long reviewer) {
        if (reviewedAt == null) {
            reviewerId = reviewer;
            reviewedAt = LocalDateTime.now(java.time.ZoneOffset.UTC);
        }
    }
}
