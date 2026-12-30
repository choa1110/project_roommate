package com.hyun.project_roommate.dto;

import com.hyun.project_roommate.domain.FreePost;
import lombok.Getter;
import lombok.NoArgsConstructor;
import java.time.LocalDateTime;

@Getter
@NoArgsConstructor
public class FreeBoardListDto {
    private boolean campusVerified;
    private Long id;
    private String title;
    private String content;
    private String userName;
    private Long writerId;
    private LocalDateTime createdAt;

    public FreeBoardListDto(FreePost entity) {
        this.campusVerified = entity.getWriter().isCampusVerified() && !entity.getWriter().isSuspended()
                && java.util.Objects.equals(entity.getCampus(),entity.getWriter().getCampus());
        this.id = entity.getId();
        this.title = entity.getTitle();
        this.content = entity.getContent();
        this.userName = entity.getWriter().getName();
        this.writerId = entity.getWriter().getId();
        this.createdAt = entity.getCreatedDate();
    }
}