package com.hyun.project_roommate.controller;

import com.hyun.project_roommate.dto.ChatMessageDto;
import com.hyun.project_roommate.dto.ChatRoomListResponseDto;
import com.hyun.project_roommate.dto.ChatRoomRequestDto;
import com.hyun.project_roommate.service.ChatService;
import org.springframework.http.ResponseEntity;
import org.springframework.messaging.handler.annotation.MessageMapping;
import org.springframework.messaging.simp.SimpMessagingTemplate;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.security.Principal;
import java.util.List;

@RestController
@RequestMapping("/api/chats")
public class ChatController {

    private final ChatService chatService;
    private final SimpMessagingTemplate messagingTemplate;

    public ChatController(ChatService chatService,
            SimpMessagingTemplate messagingTemplate) {
        this.chatService = chatService;
        this.messagingTemplate = messagingTemplate;
    }

    @PostMapping("/room")
    public ResponseEntity<Long> enterChatRoom(@RequestBody ChatRoomRequestDto req, Authentication authentication) {
        String buyerEmail = authentication.getName();
        Long roomId = chatService.createOrGetChatRoom(req.getPostId(), req.getPostType(), req.getSellerId(), buyerEmail);
        return ResponseEntity.ok(roomId);
    }

    @GetMapping
    public ResponseEntity<List<ChatRoomListResponseDto>> getChatRooms(Principal principal){
        List<ChatRoomListResponseDto> responses = chatService.getMyChatRooms(principal.getName());
        return ResponseEntity.ok(responses);
    }

    @MessageMapping("/chat/message")
    public void sendMessage(ChatMessageDto messageDto, Principal principal) {
        if (messageDto.getMessage()==null || messageDto.getMessage().isBlank() || messageDto.getMessage().length()>2000) return;
        ChatMessageDto saved = chatService.saveMessage(messageDto, principal.getName());
        messagingTemplate.convertAndSend("/sub/chat/room/" + saved.getRoomId(), saved);
        refreshLists(saved.getRoomId(), principal);
    }

    @GetMapping("/room/{roomId}/messages")
    public ResponseEntity<List<ChatMessageDto>> getPastMessages(
            @PathVariable Long roomId,
            @RequestParam(required = false) Long beforeId,
            @RequestParam(required = false) Long afterId, Principal principal
    ) {
        List<ChatMessageDto> responses = chatService.getChatMessages(roomId, beforeId, afterId, principal.getName());
        return ResponseEntity.ok(responses);
    }

    @PatchMapping("/room/{roomId}/read")
    public ResponseEntity<Void> markAsRead(@PathVariable Long roomId, Principal principal,
            @org.springframework.web.bind.annotation.RequestParam(required=false) Long through) {
        var readSignal = chatService.markMessagesAsRead(roomId, principal.getName(), through);

        messagingTemplate.convertAndSend("/sub/chat/room/" + roomId, readSignal);

        refreshLists(roomId, principal);
        return ResponseEntity.ok().build();
    }

    private void refreshLists(Long roomId, Principal principal) {
        for (Long id : chatService.participantIds(roomId, principal.getName())) {
            messagingTemplate.convertAndSend("/sub/user/" + id + "/list", roomId);
        }
    }
}
