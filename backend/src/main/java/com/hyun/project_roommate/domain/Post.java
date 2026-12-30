package com.hyun.project_roommate.domain;

import jakarta.persistence.*;
import lombok.AccessLevel;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import org.springframework.data.annotation.CreatedDate;
import org.springframework.data.jpa.domain.support.AuditingEntityListener;

import java.time.LocalDateTime;

@Entity
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class Post extends BaseTimeEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable=false)
    private boolean hidden;

    private String lifestyle;

    @Column(nullable = false)
    private String title;

    @Column(columnDefinition = "TEXT")
    private String content;

    private String campus;

    private int rent;
    private int deposit;

    @Enumerated(EnumType.STRING)
    private Gender gender;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "member_id")
    private Member writer;

    private String location;
    private String moveInDate;
    private Boolean smokingOk;

    @Builder
    public Post(String title, String content, String campus, int rent, int deposit, String postType, Gender gender, Member writer, String location, String moveInDate, Boolean smokingOk) {
        this.title = title;
        this.content = content;
        this.campus = campus;
        this.rent = rent;
        this.deposit = deposit;
        this.gender = gender;
        this.writer = writer;
        this.location = location;
        this.moveInDate = moveInDate;
        this.smokingOk = smokingOk;
    }

    public void changeHabits(String tags) { lifestyle = Habits.normalize(tags); }

    public void update(String title, String content, int rent, int deposit, String location, String moveInDate, Boolean smokingOk){
        this.title = title;
        this.content = content;
        this.rent = rent;
        this.deposit = deposit;
        this.location = location;
        this.moveInDate = moveInDate;
        this.smokingOk = smokingOk;
    }
}
