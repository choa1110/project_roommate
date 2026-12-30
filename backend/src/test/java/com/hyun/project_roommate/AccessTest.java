package com.hyun.project_roommate;

import com.hyun.project_roommate.domain.*;
import com.hyun.project_roommate.dto.ChatMessageDto;
import com.hyun.project_roommate.repository.*;
import com.hyun.project_roommate.service.*;
import org.junit.jupiter.api.Test;
import org.springframework.security.access.AccessDeniedException;
import java.util.Optional;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class AccessTest {
    @Test void onlyInternalErrorDispatchPreservesEnrollmentFailure() throws Exception {
        var tokens = mock(com.hyun.project_roommate.jwt.JwtTokenProvider.class);
        var filter = new com.hyun.project_roommate.jwt.JwtAuthenticationFilter(tokens);
        var request = new org.springframework.mock.web.MockHttpServletRequest("POST", "/error");
        request.addHeader("Authorization", "Bearer fixture");
        var chain = mock(jakarta.servlet.FilterChain.class);
        var response = new org.springframework.mock.web.MockHttpServletResponse();
        response.setStatus(429);
        request.setDispatcherType(jakarta.servlet.DispatcherType.ERROR);
        filter.doFilter(request, response, chain);
        verifyNoInteractions(tokens);
        verify(chain).doFilter(request, response);
        assertEquals(429, response.getStatus());

        request.setDispatcherType(jakarta.servlet.DispatcherType.REQUEST);
        filter.doFilter(request, response, chain);
        verify(tokens).validateToken("fixture");
    }

    private final Member seller = Member.builder().email("a@example.invalid").build();
    private final Member buyer = Member.builder().email("b@example.invalid").build();

    @Test void chatAccess() {
        seller.updateCampus("Test");
        buyer.updateCampus("Test");
        seller.verifyCampus("seller","example.invalid");
        buyer.verifyCampus("buyer","example.invalid");
        var rooms = mock(ChatRoomRepository.class);
        var messages = mock(ChatMessageRepository.class);
        when(rooms.findById(1L)).thenReturn(Optional.of(new ChatRoom(1L, "HOUSE", seller, buyer)));
        var chat = new ChatService(rooms, messages, mock(MemberRepository.class), mock(HouseRepository.class), mock(PostRepository.class), mock(com.hyun.project_roommate.repository.ChatBlockRepository.class),new com.hyun.project_roommate.service.WriteGuard());
        assertSame(seller, chat.requireParticipant(1L, seller.getEmail()));
        assertSame(buyer, chat.requireParticipant(1L, buyer.getEmail()));
        assertThrows(AccessDeniedException.class, () -> chat.requireParticipant(2L, buyer.getEmail()));
        assertThrows(AccessDeniedException.class, () -> chat.requireParticipant(1L, "other"));
        assertThrows(AccessDeniedException.class, () -> chat.getChatMessages(1L, null, null, "other"));
        assertThrows(AccessDeniedException.class, () -> chat.markMessagesAsRead(1L, "other"));
        assertThrows(AccessDeniedException.class, () -> chat.saveMessage(ChatMessageDto.builder().roomId(1L).build(), "other"));
        verifyNoInteractions(messages);
    }

    @Test void videoAccess() {
        var houses = mock(HouseRepository.class);
        var house = House.builder().writer(seller).build();
        when(houses.findLockedById(1L)).thenReturn(Optional.of(house));
        var video = new VideoService(null, houses, null);
        assertThrows(AccessDeniedException.class, () -> video.generatePresignedUrl(1L, "mp4", 12L, "other"));
        assertThrows(AccessDeniedException.class, () -> video.acknowledgeUpload(1L, "other"));
        house.updateVideoStatus(VideoStatus.PROCESSING);
        video.acknowledgeUpload(1L, seller.getEmail());
        assertEquals(VideoStatus.PROCESSING, house.getVideoStatus());
    }
}
