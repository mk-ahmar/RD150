package com.rd150.webapp.controller;

import com.rd150.webapp.dto.ChatMessageResponse;
import com.rd150.webapp.dto.ChatMessagesPageResponse;
import com.rd150.webapp.dto.MarkReadRequest;
import com.rd150.webapp.dto.SendMessageRequest;
import com.rd150.webapp.dto.TypingStatusRequest;
import com.rd150.webapp.model.UserAccount;
import com.rd150.webapp.service.ChatService;
import com.rd150.webapp.service.CurrentUserResolver;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import java.util.Map;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/chats")
public class ChatController {

    private final CurrentUserResolver currentUserResolver;
    private final ChatService chatService;

    public ChatController(CurrentUserResolver currentUserResolver, ChatService chatService) {
        this.currentUserResolver = currentUserResolver;
        this.chatService = chatService;
    }

    @GetMapping("/{friendId}/messages")
    public ResponseEntity<ChatMessagesPageResponse> getMessages(
        @PathVariable Long friendId,
        @RequestParam(name = "afterId", required = false) Long afterId,
        @RequestParam(name = "beforeId", required = false) Long beforeId,
        HttpServletRequest servletRequest
    ) {
        UserAccount currentUser = currentUserResolver.requireWithUsername(servletRequest);
        ChatMessagesPageResponse page = chatService.getMessages(
            currentUser,
            friendId,
            afterId,
            beforeId
        );
        return ResponseEntity
            .ok()
            .header(HttpHeaders.CACHE_CONTROL, "no-store")
            .body(page);
    }

    @PostMapping("/{friendId}/messages")
    public ResponseEntity<Map<String, Object>> sendMessage(
        @PathVariable Long friendId,
        @Valid @RequestBody SendMessageRequest request,
        HttpServletRequest servletRequest
    ) {
        UserAccount currentUser = currentUserResolver.requireWithUsername(servletRequest);
        ChatMessageResponse created = chatService.sendMessage(currentUser, friendId, request);
        return ResponseEntity
            .status(HttpStatus.CREATED)
            .header(HttpHeaders.CACHE_CONTROL, "no-store")
            .body(Map.of("message", created));
    }

    @PostMapping("/{friendId}/read")
    public ResponseEntity<Map<String, Object>> markRead(
        @PathVariable Long friendId,
        @RequestBody(required = false) MarkReadRequest request,
        HttpServletRequest servletRequest
    ) {
        UserAccount currentUser = currentUserResolver.requireWithUsername(servletRequest);
        Long upToId = request == null ? null : request.upToId();
        int readCount = chatService.markRead(currentUser, friendId, upToId);
        return ResponseEntity
            .ok()
            .header(HttpHeaders.CACHE_CONTROL, "no-store")
            .body(Map.of("readCount", readCount));
    }

    @PostMapping("/{friendId}/typing")
    public ResponseEntity<Map<String, Object>> updateTyping(
        @PathVariable Long friendId,
        @Valid @RequestBody TypingStatusRequest request,
        HttpServletRequest servletRequest
    ) {
        UserAccount currentUser = currentUserResolver.requireWithUsername(servletRequest);
        chatService.updateTypingStatus(
            currentUser,
            friendId,
            Boolean.TRUE.equals(request.typing())
        );
        return ResponseEntity
            .ok()
            .header(HttpHeaders.CACHE_CONTROL, "no-store")
            .body(Map.of("ok", true));
    }
}
