package com.rozgar.backend.chat.config;

import com.rozgar.backend.auth.entity.User;
import com.rozgar.backend.auth.service.JwtService;
import com.rozgar.backend.auth.service.UserDetailsServiceImpl;
import com.rozgar.backend.chat.entity.ConversationThread;
import com.rozgar.backend.chat.repository.ThreadRepository;
import com.rozgar.backend.common.exception.ForbiddenException;
import com.rozgar.backend.common.exception.UnauthorizedException;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.messaging.Message;
import org.springframework.messaging.MessageChannel;
import org.springframework.messaging.simp.stomp.StompCommand;
import org.springframework.messaging.simp.stomp.StompHeaderAccessor;
import org.springframework.messaging.support.ChannelInterceptor;
import org.springframework.messaging.support.MessageHeaderAccessor;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.stereotype.Component;

import java.util.List;

@Slf4j
@Component
@RequiredArgsConstructor
public class StompChannelInterceptor implements ChannelInterceptor {

    private final JwtService jwtService;
    private final UserDetailsServiceImpl userDetailsService;
    private final ThreadRepository threadRepository;

    @Override
    public Message<?> preSend(Message<?> message, MessageChannel channel) {
        StompHeaderAccessor accessor = MessageHeaderAccessor.getAccessor(message, StompHeaderAccessor.class);

        if (accessor != null && accessor.getCommand() != null) {
            StompCommand command = accessor.getCommand();

            if (StompCommand.CONNECT.equals(command)) {
                String authHeader = accessor.getFirstNativeHeader("Authorization");
                String token = null;

                if (authHeader != null && authHeader.startsWith("Bearer ")) {
                    token = authHeader.substring(7);
                } else {
                    List<String> tokenHeaders = accessor.getNativeHeader("token");
                    if (tokenHeaders != null && !tokenHeaders.isEmpty()) {
                        token = tokenHeaders.get(0);
                    }
                }

                if (token != null && !token.isBlank()) {
                    try {
                        String email = jwtService.extractEmail(token);
                        if (email != null) {
                            User user = (User) userDetailsService.loadUserByUsername(email);
                            if (user != null && user.isEnabled() && jwtService.isTokenValid(token, user)) {
                                UsernamePasswordAuthenticationToken auth =
                                        new UsernamePasswordAuthenticationToken(user, null, user.getAuthorities());
                                accessor.setUser(auth);
                            }
                        }
                    } catch (Exception e) {
                        log.warn("STOMP CONNECT token validation failed: {}", e.getMessage());
                    }
                }
            } else if (StompCommand.SUBSCRIBE.equals(command)) {
                String destination = accessor.getDestination();
                if (destination != null && destination.startsWith("/topic/thread/")) {
                    String threadIdStr = destination.substring("/topic/thread/".length());
                    try {
                        Long threadId = Long.parseLong(threadIdStr);
                        if (!(accessor.getUser() instanceof UsernamePasswordAuthenticationToken auth) ||
                                !(auth.getPrincipal() instanceof User user)) {
                            throw new UnauthorizedException("Authentication required to subscribe to chat topics.");
                        }

                        ConversationThread thread = threadRepository.findById(threadId)
                                .orElseThrow(() -> new ForbiddenException("Thread not found"));

                        boolean isBuyer = thread.getBuyerUserId().equals(user.getId());
                        boolean isSeller = thread.getSellerUserId() != null && thread.getSellerUserId().equals(user.getId());

                        if (!isBuyer && !isSeller) {
                            throw new ForbiddenException("You are not a participant in this conversation thread.");
                        }
                    } catch (NumberFormatException e) {
                        throw new ForbiddenException("Invalid thread destination format");
                    }
                }
            } else if (StompCommand.SEND.equals(command)) {
                throw new ForbiddenException("Direct client SEND over WebSocket is disabled. Send messages via REST API.");
            }
        }

        return message;
    }
}
