package com.hyun.project_roommate.domain;

import jakarta.persistence.*;
import lombok.*;

@Entity @Getter @NoArgsConstructor
@Table(uniqueConstraints = @UniqueConstraint(columnNames={"owner_id","target_id"}))
public class ChatBlock {
    @Id @GeneratedValue(strategy=GenerationType.IDENTITY)
    private Long id;
    @Column(name="owner_id") private Long ownerId;
    @Column(name="target_id") private Long targetId;

    public ChatBlock(Long owner, Long target) {
        ownerId = owner;
        targetId = target;
    }
}
