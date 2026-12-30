package com.hyun.project_roommate.dto;

import lombok.Getter;

@Getter
public class ChatRoomRequestDto {
    private Long postId;
    private String postType;
    private Long sellerId;
}