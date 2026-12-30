package com.hyun.project_roommate;

import com.hyun.project_roommate.domain.*;
import com.hyun.project_roommate.service.ChatService;
import jakarta.persistence.EntityManager;
import org.hibernate.SessionFactory;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.context.annotation.Import;

import static org.assertj.core.api.Assertions.assertThat;

@DataJpaTest(showSql = false, properties = {
    "spring.flyway.enabled=false", "spring.jpa.hibernate.ddl-auto=create-drop",
    "spring.jpa.properties.hibernate.generate_statistics=true",
    "spring.jpa.database-platform=org.hibernate.dialect.H2Dialect"
})
@Import({ChatService.class, com.hyun.project_roommate.service.WriteGuard.class})
class ChatRoomListTest {
    @Autowired EntityManager em;
    @Autowired ChatService service;

    @org.junit.jupiter.api.Test
    void hidesBlockedAndUnverifiedRooms() {
        Member me = member("viewer"), blocked = member("blocked"), pending = member("pending");
        pending.verifyCampus(null, "example.invalid");
        Member outside = Member.builder().name("outside").email("other@example.invalid")
                .provider("test").campus("다른대학교").build();
        outside.verifyCampus("outside", "example.invalid");
        em.persist(outside);
        em.persist(new ChatBlock(blocked.getId(), me.getId()));
        for (Member other : java.util.List.of(blocked, pending, outside))
            em.persist(ChatRoom.builder().seller(other).buyer(me).postId(other.getId()).postType("HOUSE").build());
        em.flush();
        em.clear();
        assertThat(service.getMyChatRooms("viewer@example.com")).isEmpty();
    }

    @ParameterizedTest
    @ValueSource(ints = {0, 10, 100})
    void listsOnlyMyRoomsWithLatestMessageAndUnreadCount(int size) {
        Member me = member("me"), other = member("other");
        em.persist(ChatRoom.builder().seller(other).buyer(member("third")).postId(500L).build());
        for (long i = 0; i < size; i++) {
            var room = ChatRoom.builder().postId(i).postType("HOUSE")
                    .seller(i % 2 == 0 ? me : other).buyer(i % 2 == 0 ? other : me).build();
            em.persist(room);
            if (i == 0) continue;
            message(room, other, "read", true);
            message(room, other, "unread", false);
            message(room, me, "latest", false);
        }
        em.flush();
        // 같은 시각에 저장된 메시지도 ID 순서대로 표시해야 한다.
        em.createQuery("update ChatMessage m set m.createdDate = :time")
                .setParameter("time", java.time.LocalDateTime.of(2026, 1, 1, 12, 0)).executeUpdate();
        em.clear();
        var stats = em.getEntityManagerFactory().unwrap(SessionFactory.class).getStatistics();
        stats.clear();
        var rooms = service.getMyChatRooms("me@example.com");
        System.out.printf("rooms=%d statements=%d%n", size, stats.getPrepareStatementCount());
        assertThat(rooms).hasSize(size);
        assertThat(stats.getPrepareStatementCount()).isEqualTo(2);
        assertThat(rooms).allMatch(r -> r.getOtherUserName().equals("other"));
        if (size > 0) {
            assertThat(rooms).filteredOn(r -> r.getLastMessageTime().isEmpty()).singleElement()
                    .satisfies(r -> assertThat(r.getUnreadCount()).isZero());
            assertThat(rooms).filteredOn(r -> r.getLastMessage().equals("latest"))
                    .hasSize(size - 1).allMatch(r -> r.getUnreadCount() == 1);
        }
    }

    private Member member(String name) {
        var member = Member.builder().name(name).email(name + "@example.com").provider("test").campus("테스트대학교").build();
        member.verifyCampus(name, "example.invalid");
        em.persist(member);
        return member;
    }

    private void message(ChatRoom room, Member sender, String text, boolean read) {
        em.persist(ChatMessage.builder().chatRoom(room).sender(sender).message(text).isRead(read).build());
    }
}
