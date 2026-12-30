package com.hyun.project_roommate.config;

import com.hyun.project_roommate.jwt.JwtTokenProvider;
import com.hyun.project_roommate.service.ChatService;
import com.hyun.project_roommate.repository.MemberRepository;
import org.springframework.messaging.*;
import org.springframework.messaging.simp.config.ChannelRegistration;
import org.springframework.messaging.simp.stomp.*;
import org.springframework.messaging.support.*;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.context.annotation.Configuration;
import org.springframework.messaging.simp.config.MessageBrokerRegistry;
import org.springframework.web.socket.config.annotation.EnableWebSocketMessageBroker;
import org.springframework.web.socket.config.annotation.StompEndpointRegistry;
import org.springframework.web.socket.config.annotation.WebSocketMessageBrokerConfigurer;

@Configuration
@EnableWebSocketMessageBroker
public class WebSocketConfig implements WebSocketMessageBrokerConfigurer {

    private final JwtTokenProvider tokens;
    private final java.util.Map<String,java.security.Principal> sessions = new java.util.concurrent.ConcurrentHashMap<>();
    private final ChatService chats;
    private final MemberRepository members;

    @org.springframework.beans.factory.annotation.Value("${APP_WEB_ORIGIN:http://localhost:8081}")
    private String webOrigin;

    public WebSocketConfig(JwtTokenProvider tokens, ChatService chats, MemberRepository members) {
        this.tokens = tokens;
        this.chats = chats;
        this.members = members;
    }

    @Override
    public void configureClientInboundChannel(ChannelRegistration registration) {
        registration.interceptors(new ChannelInterceptor() {
            @Override
            public Message<?> preSend(Message<?> message, MessageChannel channel) {
                StompHeaderAccessor h = MessageHeaderAccessor.getAccessor(message, StompHeaderAccessor.class);
                if (h == null) throw new AccessDeniedException("Invalid frame");
                StompCommand command = h.getCommand();
                if (command == null || command == StompCommand.DISCONNECT || command == StompCommand.UNSUBSCRIBE) return message;
                if (command == StompCommand.CONNECT || command == StompCommand.STOMP) {
                    String auth = h.getFirstNativeHeader("Authorization");
                    if (auth == null || !auth.startsWith("Bearer ") || !tokens.validateToken(auth.substring(7)))
                        throw new AccessDeniedException("Login required");
                    h.setUser(tokens.getAuthentication(auth.substring(7)));
                    if (!tokens.current(h.getUser(), false)) throw new AccessDeniedException("Login required");
                    if (h.getSessionId() != null) sessions.put(h.getSessionId(), h.getUser());
                    h.removeNativeHeader("Authorization");
                    return message;
                }
                if (!tokens.current(h.getUser(), false)) throw new AccessDeniedException("Login required");
                String email = h.getUser().getName();
                String dest = h.getDestination();
                if (command == StompCommand.SEND && "/pub/chat/message".equals(dest)) return message;
                if (command == StompCommand.SUBSCRIBE && dest != null) {
                    if ("/sub/boards".equals(dest)) return message;
                    if (dest.matches("/sub/chat/room/[1-9][0-9]*")) {
                        chats.requireParticipant(Long.valueOf(dest.substring(dest.lastIndexOf('/') + 1)), email);
                        return message;
                    }
                    if (members.findByEmail(email).filter(m -> dest.equals("/sub/user/" + m.getId() + "/list")).isPresent())
                        return message;
                }
                throw new AccessDeniedException("Forbidden");
            }
        });
    }


    @org.springframework.context.event.EventListener
    public void disconnected(org.springframework.web.socket.messaging.SessionDisconnectEvent event) {
        sessions.remove(event.getSessionId());
    }

    @Override
    public void configureClientOutboundChannel(ChannelRegistration registration) {
        registration.interceptors(new ChannelInterceptor() {
            @Override public Message<?> preSend(Message<?> message, MessageChannel channel) {
                var headers = message.getHeaders();
                if (org.springframework.messaging.simp.SimpMessageHeaderAccessor.getMessageType(headers)
                        != org.springframework.messaging.simp.SimpMessageType.MESSAGE) return message;
                String id = org.springframework.messaging.simp.SimpMessageHeaderAccessor.getSessionId(headers);
                var user = id == null ? null : sessions.get(id);
                if (user == null || !tokens.current(user, false)) return null;
                String dest = org.springframework.messaging.simp.SimpMessageHeaderAccessor.getDestination(headers);
                if (dest != null && dest.startsWith("/sub/chat/room/")) {
                    try { chats.requireParticipant(Long.valueOf(dest.substring(dest.lastIndexOf('/') + 1)), user.getName()); }
                    catch (AccessDeniedException | NumberFormatException denied) { return null; }
                }
                return message;
            }
        });
    }

    @Override
    public void registerStompEndpoints(StompEndpointRegistry registry) {
        registry.addEndpoint("/ws-chat")
                .setAllowedOrigins(webOrigin);
    }

    @Override
    public void configureMessageBroker(MessageBrokerRegistry registry) {
        registry.enableSimpleBroker("/sub");

        registry.setApplicationDestinationPrefixes("/pub");
    }
}
