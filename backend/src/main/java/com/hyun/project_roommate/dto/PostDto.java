package com.hyun.project_roommate.dto;

import com.hyun.project_roommate.domain.Gender;
import com.hyun.project_roommate.domain.Post;
import lombok.Getter;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

@Getter
@NoArgsConstructor
public class PostDto {
    private boolean campusVerified;
    private Long id;
    private String lifestyle;
    private String title;
    private String content;
    private String campus;
    private int rent;
    private int deposit;
    private Gender gender;
    private String writerName;
    private Long writerId;
    private LocalDateTime createdDate;
    private String location;
    private String moveInDate;
    private Boolean smokingOk;

    // Entity -> DTO 변환 생성자
    public PostDto(Post entity) {
        this.campusVerified = entity.getWriter().isCampusVerified() && !entity.getWriter().isSuspended()
                && java.util.Objects.equals(entity.getCampus(),entity.getWriter().getCampus());
        this.id = entity.getId();
        this.lifestyle = entity.getLifestyle();
        this.title = entity.getTitle();
        this.content = entity.getContent();
        this.campus = entity.getCampus();
        this.rent = entity.getRent();
        this.deposit = entity.getDeposit();
        this.gender = entity.getGender();
        this.writerName = entity.getWriter().getName();
        this.writerId = entity.getWriter().getId();
        this.createdDate = entity.getCreatedDate();

        this.location = entity.getLocation();
        this.moveInDate = entity.getMoveInDate();
        this.smokingOk = entity.getSmokingOk();
    }
}