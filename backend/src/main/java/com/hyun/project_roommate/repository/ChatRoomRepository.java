package com.hyun.project_roommate.repository;

import com.hyun.project_roommate.domain.ChatRoom;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import java.time.LocalDateTime;
import java.util.Optional;
import java.util.List;

public interface ChatRoomRepository extends JpaRepository<ChatRoom, Long> {
    Optional<ChatRoom> findByPostIdAndPostTypeAndBuyerIdAndSellerId(
            Long postId, String postType, Long buyerId, Long sellerId
    );

    interface RoomSummary {
        Long getRoomId();
        String getOtherUserName();
        String getPostType();
        String getLastMessage();
        LocalDateTime getLastMessageTime();
        int getUnreadCount();
    }

    // 읽지 않은 수는 방 전체에서 계산하고, 마지막 메시지 한 건만 반환한다.
    @Query(value = """
        select s.room_id as "roomId", u.name as "otherUserName", s.post_type as "postType",
               s.message as "lastMessage", s.created_date as "lastMessageTime",
               s.unread_count as "unreadCount"
        from (
            select r.id as room_id, r.post_type, m.message, m.created_date,
                   case when r.seller_id = :me then r.buyer_id else r.seller_id end as other_id,
                   count(case when m.is_read = false and m.sender_id <> :me then 1 end)
                       over (partition by r.id) as unread_count,
                   row_number() over (partition by r.id order by m.created_date desc, m.id desc) as rn
            from chat_room r
            left join chat_message m on m.chat_room_id = r.id
            where r.seller_id = :me or r.buyer_id = :me
        ) s
        join member u on u.id = s.other_id
        join member self_member on self_member.id = :me
        where s.rn = 1
          and not exists (select 1 from chat_block b where
             (b.owner_id = :me and b.target_id = u.id) or (b.owner_id = u.id and b.target_id = :me))
          and (u.provider = 'deleted' or (
             u.campus = self_member.campus and not u.suspended and not self_member.suspended
             and u.campus_email_hash is not null and self_member.campus_email_hash is not null
             and u.campus_verified_until > current_timestamp
             and self_member.campus_verified_until > current_timestamp))
        order by s.created_date desc nulls last, s.room_id desc
        """, nativeQuery = true)
    List<RoomSummary> findSummaries(@Param("me") Long memberId);
}
