package com.hyun.project_roommate.domain;

import jakarta.persistence.*;

@Entity
@Table(name="pilot_notice")
public class PilotNotice {
    @Id @GeneratedValue(strategy=GenerationType.IDENTITY)
    private Long id;
    @Column(nullable=false,length=120) private String title;
    @Column(nullable=false,length=1000) private String body;
    @Column(nullable=false) private boolean published;
}
