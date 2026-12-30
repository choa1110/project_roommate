package com.hyun.project_roommate.repository;

import com.hyun.project_roommate.domain.ChatMessage;
import com.hyun.project_roommate.domain.ChatRoom;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Optional;

public interface ChatMessageRepository extends JpaRepository<ChatMessage, Long> {
    @Modifying(clearAutomatically = true)
    @Transactional
    @Query("UPDATE ChatMessage m SET m.isRead = true WHERE m.chatRoom.id = :roomId AND m.sender.id != :myId AND m.isRead = false AND m.id <= :through")
    void markAsRead(@Param("roomId") Long roomId, @Param("myId") Long myId, @Param("through") Long through);

    Optional<ChatMessage> findTopByChatRoomIdOrderByIdDesc(Long roomId);

    // 방에 처음 들어갈 때 (가장 최근 20개)
    List<ChatMessage> findTop20ByChatRoomIdOrderByIdDesc(Long roomId);

    // 과거로 스크롤 올릴 때 (beforeId 보다 예전 메시지 20개)
    List<ChatMessage> findTop20ByChatRoomIdAndIdLessThanOrderByIdDesc(Long roomId, Long beforeId);

    // 앱 다시 켰을 때 동기화 (afterId 보다 새로운 메시지 전부)
    List<ChatMessage> findByChatRoomIdAndIdGreaterThanOrderByIdAsc(Long roomId, Long afterId);
}