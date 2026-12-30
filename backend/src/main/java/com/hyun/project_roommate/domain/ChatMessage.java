package com.hyun.project_roommate.domain;

import jakarta.persistence.*;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import java.time.LocalDateTime;

@Entity
@Getter
@NoArgsConstructor
public class ChatMessage {

    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "chat_room_id")
    private ChatRoom chatRoom;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "sender_id")
    private Member sender;

    @Column(columnDefinition = "TEXT")
    private String message;

    private Boolean isRead;

    private LocalDateTime createdDate;


    @Builder
    public ChatMessage(ChatRoom chatRoom, Member sender, String message, Boolean isRead) {
        this.chatRoom = chatRoom;
        this.sender = sender;
        this.message = message;
        this.isRead = (isRead != null) ? isRead : false;
        this.createdDate = LocalDateTime.now();
    }
}