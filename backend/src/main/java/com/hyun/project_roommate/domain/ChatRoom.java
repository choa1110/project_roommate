package com.hyun.project_roommate.domain;

import jakarta.persistence.*;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import java.time.LocalDateTime;

@Entity
@Getter
@NoArgsConstructor
public class ChatRoom {

    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    private Long postId;
    private String postType;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "seller_id")
    private Member seller;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "buyer_id")
    private Member buyer;

    private LocalDateTime createdDate;

    @Builder
    public ChatRoom(Long postId, String postType, Member seller, Member buyer) {
        this.postId = postId;
        this.postType = postType;
        this.seller = seller;
        this.buyer = buyer;
        this.createdDate = LocalDateTime.now();
    }
}
