package com.hyun.project_roommate.service;

import com.hyun.project_roommate.domain.ChatMessage;
import com.hyun.project_roommate.domain.ChatRoom;
import com.hyun.project_roommate.domain.Member;
import com.hyun.project_roommate.dto.ChatMessageDto;
import com.hyun.project_roommate.dto.ChatRoomListResponseDto;
import com.hyun.project_roommate.repository.ChatMessageRepository;
import com.hyun.project_roommate.repository.ChatRoomRepository;
import com.hyun.project_roommate.repository.MemberRepository;
import com.hyun.project_roommate.repository.HouseRepository;
import com.hyun.project_roommate.repository.PostRepository;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Collections;
import java.util.List;
import java.util.stream.Collectors;

@Service
public class ChatService {

    private final WriteGuard guard;
    private final ChatRoomRepository chatRoomRepository;
    private final ChatMessageRepository chatMessageRepository;
    private final MemberRepository memberRepository;

    private final com.hyun.project_roommate.repository.ChatBlockRepository blocks;
    private final HouseRepository houses;
    private final PostRepository posts;

    public ChatService(ChatRoomRepository chatRoomRepository,
            ChatMessageRepository chatMessageRepository,
            MemberRepository memberRepository, HouseRepository houses, PostRepository posts,
            com.hyun.project_roommate.repository.ChatBlockRepository blocks, WriteGuard guard) {
        this.guard=guard;
        this.blocks = blocks;
        this.houses = houses;
        this.posts = posts;
        this.chatRoomRepository = chatRoomRepository;
        this.chatMessageRepository = chatMessageRepository;
        this.memberRepository = memberRepository;
    }

    @Transactional
    public Long createOrGetChatRoom(Long postId, String postType, Long sellerId, String buyerEmail) {
        Member buyer = memberRepository.findByEmail(buyerEmail)
                .orElseThrow(() -> new IllegalArgumentException("구매자를 찾을 수 없습니다."));
        if (postId == null || postType == null) throw new AccessDeniedException("Invalid listing");
        var view = Visibility.forUser(buyer, blocks);
        Member seller = switch (postType) {
            case "HOUSE" -> houses.findById(postId).filter(view::house).map(h -> h.getWriter()).orElse(null);
            case "ROOMMATE" -> posts.findById(postId).filter(view::post).map(p -> p.getWriter()).orElse(null);
            default -> null;
        };
        if (seller == null || seller.isSuspended() || buyer.isSuspended() || blocks.blocked(buyer.getId(), seller.getId()) || !seller.getId().equals(sellerId)) {
            throw new AccessDeniedException("Invalid listing");
        }

        // 자신이 작성한 글에 연락하기를 누르는 것 방지
        if (buyer.getId().equals(seller.getId())) {
            throw new IllegalArgumentException("자신의 게시글에는 채팅을 걸 수 없습니다.");
        }

        // 기존에 대화하던 방이 있는지 확인
        return chatRoomRepository.findByPostIdAndPostTypeAndBuyerIdAndSellerId(
                        postId, postType, buyer.getId(), seller.getId()
                ).map(ChatRoom::getId) // 방이 있으면 기존 방 번호 리턴
                .orElseGet(() -> {     // 없으면 새로 만들어서 번호 리턴
                    ChatRoom newRoom = ChatRoom.builder()
                            .postId(postId)
                            .postType(postType)
                            .seller(seller)
                            .buyer(buyer)
                            .build();
                    return chatRoomRepository.save(newRoom).getId();
                });
    }

    @Transactional(readOnly = true)
    public List<Long> participantIds(Long roomId, String email) {
        var room = chatRoomRepository.findById(roomId).orElseThrow();
        participant(room, email);
        return List.of(room.getSeller().getId(), room.getBuyer().getId());
    }

    // 메시지 저장하기
    @Transactional
    public ChatMessageDto saveMessage(ChatMessageDto dto, String email) {
        ChatRoom room = chatRoomRepository.findById(dto.getRoomId())
                .orElseThrow(() -> new IllegalArgumentException("채팅방을 찾을 수 없습니다."));
        Member sender = participant(room, email);
        if (room.getSeller().isSuspended() || room.getBuyer().isSuspended() ||
                "deleted".equals(room.getBuyer().getProvider()) || "deleted".equals(room.getSeller().getProvider()))
            throw new AccessDeniedException("Unavailable");

        guard.check(sender.getId(),"chat",room.getId(),dto.getMessage());
        ChatMessage message = ChatMessage.builder()
                .chatRoom(room)
                .sender(sender)
                .message(dto.getMessage())
                .isRead(false)
                .build();

        ChatMessage savedMessage = chatMessageRepository.save(message);
        return ChatMessageDto.builder()
                .id(savedMessage.getId())
                .createdDate(savedMessage.getCreatedDate())
                .roomId(dto.getRoomId())
                .senderId(sender.getId())
                .message(dto.getMessage())
                .isRead(false)
                .build();
    }

    @Transactional(readOnly = true)
    public List<ChatRoomListResponseDto> getMyChatRooms(String email){
        Member me = memberRepository.findByEmail(email)
                .orElseThrow(() -> new IllegalArgumentException("사용자를 찾을 수 없습니다."));

        return chatRoomRepository.findSummaries(me.getId()).stream()
                .map(row -> ChatRoomListResponseDto.builder()
                        .roomId(row.getRoomId())
                        .otherUserName(row.getOtherUserName())
                        .postType(row.getPostType())
                        .lastMessage(row.getLastMessage() == null ? "대화가 없습니다." : row.getLastMessage())
                        .lastMessageTime(row.getLastMessageTime() == null ? "" : row.getLastMessageTime().toString())
                        .unreadCount(row.getUnreadCount())
                        .build()).toList();
    }

    @Transactional(readOnly = true)
    public List<ChatMessageDto> getChatMessages(Long roomId, Long beforeId, Long afterId, String email) {
        requireParticipant(roomId, email);
        List<ChatMessage> messages;
        if (afterId != null) {
            messages = chatMessageRepository.findByChatRoomIdAndIdGreaterThanOrderByIdAsc(roomId, afterId);
        } else if (beforeId != null) {
            messages = chatMessageRepository.findTop20ByChatRoomIdAndIdLessThanOrderByIdDesc(roomId, beforeId);
        } else {
            messages = chatMessageRepository.findTop20ByChatRoomIdOrderByIdDesc(roomId);
        }
        if (afterId == null) {
            Collections.reverse(messages);
        }
        return messages.stream()
                .map(msg -> ChatMessageDto.builder()
                        .id(msg.getId())
                        .createdDate(msg.getCreatedDate())
                        .roomId(msg.getChatRoom().getId())
                        .senderId(msg.getSender().getId())
                        .message(msg.getMessage())
                        .isRead(msg.getIsRead())
                        .build())
                .collect(Collectors.toList());
    }

    @Transactional
    public Long markMessagesAsRead(Long roomId, String email) {
        Member me = requireParticipant(roomId, email);
        return markMessagesAsRead(roomId,email,null).getSenderId();
    }

    @Transactional
    public ChatMessageDto markMessagesAsRead(Long roomId, String email, Long through) {
        Member me = requireParticipant(roomId,email);
        long latest=chatMessageRepository.findTopByChatRoomIdOrderByIdDesc(roomId).map(ChatMessage::getId).orElse(0L);
        long limit=through==null ? latest : Math.max(0,Math.min(through,latest));
        chatMessageRepository.markAsRead(roomId,me.getId(),limit);
        return ChatMessageDto.builder().roomId(roomId).senderId(me.getId()).readThrough(limit).message("READ_EVENT").build();
    }

    @Transactional(readOnly = true)
    public Member requireParticipant(Long id, String email) {
        ChatRoom room = chatRoomRepository.findById(id)
                .orElseThrow(() -> new org.springframework.security.access.AccessDeniedException("Forbidden"));
        return participant(room, email);
    }

    private boolean sameSchool(ChatRoom room) {
        var a = room.getBuyer();
        var b = room.getSeller();
        if ("deleted".equals(a.getProvider()) || "deleted".equals(b.getProvider())) return true;
        return a.getCampus()!=null && a.getCampus().equals(b.getCampus())
            && a.isCampusVerified() && b.isCampusVerified() && !a.isSuspended() && !b.isSuspended();
    }

    private Member participant(ChatRoom room, String email) {
        if (!sameSchool(room)) throw new AccessDeniedException("Unavailable");
        if (blocks.blocked(room.getBuyer().getId(), room.getSeller().getId())) throw new AccessDeniedException("Forbidden");
        if (email.equals(room.getBuyer().getEmail())) return room.getBuyer();
        if (email.equals(room.getSeller().getEmail())) return room.getSeller();
        throw new org.springframework.security.access.AccessDeniedException("Forbidden");
    }
}
