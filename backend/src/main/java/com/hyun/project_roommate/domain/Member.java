package com.hyun.project_roommate.domain;

import jakarta.persistence.*;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;

@Entity
@org.hibernate.annotations.DynamicUpdate
@Getter
@NoArgsConstructor
@Table(name = "member")
public class Member {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, unique = true)
    private String email;

    @Column(nullable = false)
    private String name;

    @Column(nullable = false)
    private String provider; // google

    @com.fasterxml.jackson.annotation.JsonIgnore
    private String providerId;

    @com.fasterxml.jackson.annotation.JsonIgnore
    @Column(columnDefinition="bytea")
    private byte[] avatar;
    public void changePhoto(byte[] data) { avatar = data; }
    public String getProfileImageUrl() {
        return avatar == null ? null : "data:image/jpeg;base64," + java.util.Base64.getEncoder().encodeToString(avatar);
    }

    @Enumerated(EnumType.STRING)
    private Gender gender;

    private String campus;

    @com.fasterxml.jackson.annotation.JsonIgnore
    @Column(unique = true, length = 64)
    private String campusEmailHash;

    private java.time.Instant campusVerifiedUntil;
    @com.fasterxml.jackson.annotation.JsonIgnore
    private String campusDomain;

    public boolean isCampusVerified() {
        return campusEmailHash != null && campusVerifiedUntil != null && campusVerifiedUntil.isAfter(java.time.Instant.now());
    }

    public void verifyCampus(String hash, String domain) {
        campusEmailHash = hash;
        campusDomain = domain;
        campusVerifiedUntil = java.time.OffsetDateTime.now(java.time.ZoneOffset.UTC).plusYears(1).toInstant();
    }

    public void rename(String nickname) { name = nickname.strip(); }


    @com.fasterxml.jackson.annotation.JsonIgnore
    private long sessionVersion;
    private boolean suspended;
    private String suspensionReason;
    private java.time.LocalDateTime suspendedAt;
    @com.fasterxml.jackson.annotation.JsonIgnore
    private Long suspendedBy;

    public void restrict(Long operator, String reason) {
        suspended = reason != null;
        suspendedBy = operator;
        suspensionReason = reason;
        suspendedAt = suspended ? java.time.LocalDateTime.now(java.time.ZoneOffset.UTC) : null;
        sessionVersion++;
    }

    public void withdraw() {
        restrict(null, null);
        provider = "deleted";
        providerId = java.util.UUID.randomUUID().toString();
        email = providerId + "@deleted.invalid";
        name = "탈퇴한 회원";
        avatar = null;
        campus = null;
        gender = null;
        { campusEmailHash = null; campusVerifiedUntil = null; campusDomain = null; }
    }

    @Builder
    public Member(String email, String name, String provider, String providerId, Gender gender, String campus) {
        this.email = email;
        this.name = name;
        this.provider = provider;
        this.providerId = providerId;
        this.gender = gender;
        this.campus = campus;
    }

    public void updateGender(Gender gender){
        this.gender = gender;
    }

    public void updateCampus(String campus) {
        if (!java.util.Objects.equals(this.campus, campus)) { campusEmailHash = null; campusVerifiedUntil = null; campusDomain = null; }
        this.campus = campus;
    }
}