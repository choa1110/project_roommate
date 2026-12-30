package com.hyun.project_roommate.dto;

import com.hyun.project_roommate.domain.House;
import lombok.Getter;
import lombok.NoArgsConstructor;
import java.time.LocalDateTime;
import com.fasterxml.jackson.annotation.JsonProperty;

@Getter
@NoArgsConstructor
public class HouseDetailDto {
    private boolean campusVerified;
    private Long id;
    private String title;
    private String description;
    private String houseType;
    private Integer rent;
    private Integer deposit;
    private String address;
    private Double area;
    private Integer rooms;
    private String availableFrom;
    private int likeCount;
    private boolean hasPhoto;
    private String videoUrl;
    private String videoStatus;

    @JsonProperty("isLiked")
    private boolean isLiked;

    private Long userId;
    private String userName;
    private LocalDateTime createdAt;

    public HouseDetailDto(House entity, boolean isLiked) {
        this.campusVerified = entity.getWriter().isCampusVerified() && !entity.getWriter().isSuspended()
                && java.util.Objects.equals(entity.getCampus(),entity.getWriter().getCampus());
        this.id = entity.getId();
        this.hasPhoto = entity.getPhoto() != null;
        this.title = entity.getTitle();
        this.description = entity.getDescription();
        this.houseType = entity.getHouseType();
        this.rent = entity.getRent() != null ? entity.getRent() : 0;
        this.deposit = entity.getDeposit() != null ? entity.getDeposit() : 0;
        this.address = entity.getAddress();
        this.area = entity.getArea() != null ? entity.getArea() : 0.0;
        this.rooms = entity.getRooms() != null ? entity.getRooms() : 0;
        this.availableFrom = entity.getAvailableFrom();
        this.userId = entity.getWriter().getId();
        this.userName = entity.getWriter().getName();
        this.createdAt = entity.getCreatedDate();
        this.likeCount = entity.getLikeCount();
        this.isLiked = isLiked;
        this.videoUrl = entity.getVideoStatus() == com.hyun.project_roommate.domain.VideoStatus.COMPLETED
                ? entity.getVideoUrl() : null;
        this.videoStatus = entity.getVideoStatus() != null ? entity.getVideoStatus().name() : "NONE";
    }
}
