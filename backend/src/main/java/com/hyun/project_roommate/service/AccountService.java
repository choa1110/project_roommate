package com.hyun.project_roommate.service;

import com.hyun.project_roommate.repository.MemberRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.http.HttpStatus;

@Service
@RequiredArgsConstructor
public class AccountService {
    private final VideoCleanup cleanup;
    private final JdbcTemplate sql;
    private final MemberRepository members;
    private final CampusVerification verification;
    private final LoginCodes codes;

    @Transactional
    public void withdraw(String email, Long expectedId, String confirmation) {
        var member = members.findLockedByEmail(email).orElseThrow();
        Long id = member.getId();
        if (!id.equals(expectedId) || !"회원 탈퇴".equals(confirmation))
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST);

        cleanup.retireAll(id);
        sql.update("delete from board_activity where author_id=?", id);
        sql.update("update house set like_count = case when like_count > 0 then like_count-1 else 0 end " +
                "where id in (select house_id from house_like where member_id=?)", id);
        sql.update("delete from house_like where member_id=? or house_id in (select id from house where member_id=?)", id, id);
        var photos=sql.queryForList("select photo_id from house where member_id=? and photo_id is not null for update",Long.class,id);
        sql.update("delete from house where member_id=?", id);
        for (Long photo:photos) sql.update("delete from house_photo where id=? and not exists (select 1 from house where photo_id=?)",photo,photo);
        sql.update("delete from post where member_id=?", id);
        sql.update("delete from free_post where member_id=?", id);
        sql.update("delete from chat_block where owner_id=? or target_id=?", id, id);
        sql.update("delete from chat_message where sender_id=?", id);
        sql.update("delete from chat_room where (seller_id=? or buyer_id=?) and not exists " +
                "(select 1 from chat_message m where m.chat_room_id=chat_room.id)", id, id);
        // Keep only a detached reference where other participants or reviewers still need it.
        var linked = sql.queryForObject("""
                select count(*) from member m where m.id=? and (
                  exists (select 1 from chat_room r where r.seller_id=m.id or r.buyer_id=m.id)
                  or exists (select 1 from safety_report s where s.reporter_id=m.id or s.subject_id=m.id or s.reviewer_id=m.id)
                  or exists (select 1 from member u where u.suspended_by=m.id))
                """, Integer.class, id);
        if (Integer.valueOf(0).equals(linked)) members.delete(member);
        else member.withdraw();
        sql.update("delete from campus_suggestion where member_id=?",id);
        verification.invalidate(id);
        codes.invalidate(email);
    }
}
