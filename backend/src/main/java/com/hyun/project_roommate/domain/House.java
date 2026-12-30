package com.hyun.project_roommate.domain;

import jakarta.persistence.*;
import lombok.AccessLevel;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;

@Entity
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class House extends BaseTimeEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false)
    private String title;

    @Column(columnDefinition = "TEXT")
    private String description;

    private String houseType;
    private Integer rent;
    private Integer deposit;
    private String address;
    private Double area;
    private Integer rooms;
    private String availableFrom;
    private String campus;

    @OneToOne(fetch = FetchType.LAZY, cascade = CascadeType.ALL, orphanRemoval = true)
    private HousePhoto photo;

    public void attachPhoto(byte[] data) {
        if (data != null) photo = new HousePhoto(data);
    }

    private boolean hidden;
    public void moderate(boolean hidden) { this.hidden = hidden; }
    private String videoUrl;

    @Enumerated(EnumType.STRING)
    private VideoStatus videoStatus = VideoStatus.NONE;

    @Column(columnDefinition = "integer default 0")
    private int likeCount = 0;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "member_id")
    private Member writer;

    @Builder
    public House(String title, String description, String houseType, Integer rent, Integer deposit,
                 String address, Double area, Integer rooms, String availableFrom,
                 String campus, Member writer) {
        this.title = title;
        this.description = description;
        this.houseType = houseType;
        this.rent = rent;
        this.deposit = deposit;
        this.address = address;
        this.area = area;
        this.rooms = rooms;
        this.availableFrom = availableFrom;
        this.campus = campus;
        this.writer = writer;
        this.likeCount = 0;
    }

    public void addLike(){
        this.likeCount += 1;
    }

    public void removeLike(){
        if(this.likeCount > 0){
            this.likeCount -= 1;
        }
    }

    public void updateVideo(String videoUrl, VideoStatus videoStatus) {
        this.videoUrl = videoUrl;
        this.videoStatus = videoStatus;
    }

    public void updateVideoStatus(VideoStatus videoStatus) {
        this.videoStatus = videoStatus;
    }
}