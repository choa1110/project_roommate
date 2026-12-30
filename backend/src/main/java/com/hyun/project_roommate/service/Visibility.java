package com.hyun.project_roommate.service;

import com.hyun.project_roommate.domain.*;
import com.hyun.project_roommate.repository.ChatBlockRepository;
import java.util.Set;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

public record Visibility(Member viewer, Set<Long> excluded) {
    public static Visibility forUser(Member viewer, ChatBlockRepository blocks) {
        return new Visibility(viewer, blocks.excluded(viewer.getId()));
    }
    public boolean visible(Member writer, String campus) {
        return campus != null && campus.equals(viewer.getCampus()) && campus.equals(writer.getCampus())
            && writer.isCampusVerified() && !writer.isSuspended() && !excluded.contains(writer.getId());
    }
    public boolean house(House house) { return !house.isHidden() && visible(house.getWriter(), house.getCampus()); }
    public boolean post(Post post) {
        return !post.isHidden() && visible(post.getWriter(), post.getCampus()) && viewer.getGender() == post.getGender()
            && post.getWriter().getGender() == post.getGender();
    }
    public boolean free(FreePost post) { return !post.isHidden() && visible(post.getWriter(), post.getCampus()); }
    public static void require(boolean visible) {
        if (!visible) throw new ResponseStatusException(HttpStatus.NOT_FOUND);
    }
}
