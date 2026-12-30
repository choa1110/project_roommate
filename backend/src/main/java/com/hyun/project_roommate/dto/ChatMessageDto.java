package com.hyun.project_roommate.dto;

import lombok.Builder;
import lombok.Getter;
import lombok.Setter;
import lombok.NoArgsConstructor;
import lombok.AllArgsConstructor;

@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ChatMessageDto {
    private Long id;
    private Long roomId;
    private Long readThrough;
    private Long senderId;
    private String message;
    private Boolean isRead;
    private java.time.LocalDateTime createdDate;
}