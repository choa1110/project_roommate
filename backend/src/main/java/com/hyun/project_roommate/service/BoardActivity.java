package com.hyun.project_roommate.service;

import com.hyun.project_roommate.domain.*;
import jakarta.persistence.*;
import org.hibernate.annotations.OnDelete;
import org.hibernate.annotations.OnDeleteAction;

@Entity
@Table(name="board_activity", uniqueConstraints={
    @UniqueConstraint(columnNames={"free_id","author_id","liked"}),
    @UniqueConstraint(columnNames={"post_id","author_id","liked"})
})
class BoardActivity {
    @Id @GeneratedValue(strategy=GenerationType.IDENTITY) Long id;
    @ManyToOne(fetch=FetchType.LAZY) @JoinColumn(name="author_id",nullable=false)
    @OnDelete(action=OnDeleteAction.CASCADE) Member author;
    @ManyToOne(fetch=FetchType.LAZY) @JoinColumn(name="free_id")
    @OnDelete(action=OnDeleteAction.CASCADE) FreePost free;
    @ManyToOne(fetch=FetchType.LAZY) @JoinColumn(name="post_id")
    @OnDelete(action=OnDeleteAction.CASCADE) Post post;
    @ManyToOne(fetch=FetchType.LAZY) @JoinColumn(name="house_id")
    @OnDelete(action=OnDeleteAction.CASCADE) House house;
    @Column(length=500) String body;
    Boolean liked;
    protected BoardActivity() {}
}
