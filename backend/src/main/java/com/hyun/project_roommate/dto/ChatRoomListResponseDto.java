package com.hyun.project_roommate.dto;

import lombok.Builder;
import lombok.Getter;

@Getter
@Builder
public class ChatRoomListResponseDto {
    private Long roomId;
    private String otherUserName;
    private String postType;
    private String lastMessage;
    private String lastMessageTime;
    private int unreadCount;
}