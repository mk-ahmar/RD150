package com.rd150.webapp.service;

import com.rd150.webapp.dto.ChatMessageResponse;
import com.rd150.webapp.dto.ChatMessagesPageResponse;
import com.rd150.webapp.dto.SendMessageRequest;
import com.rd150.webapp.model.ChatMessage;
import com.rd150.webapp.model.ChatRequest;
import com.rd150.webapp.model.ChatRequestStatus;
import com.rd150.webapp.model.PresenceStatus;
import com.rd150.webapp.model.UserAccount;
import com.rd150.webapp.repository.ChatMessageRepository;
import com.rd150.webapp.repository.ChatRequestRepository;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import org.springframework.data.domain.PageRequest;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class ChatService {

    private static final int MESSAGE_PAGE_SIZE = 100;
    private static final int MESSAGE_FETCH_SIZE = MESSAGE_PAGE_SIZE + 1;

    private final ChatRequestRepository chatRequestRepository;
    private final ChatMessageRepository chatMessageRepository;
    private final TypingStatusService typingStatusService;
    private final PresenceService presenceService;

    public ChatService(
        ChatRequestRepository chatRequestRepository,
        ChatMessageRepository chatMessageRepository,
        TypingStatusService typingStatusService,
        PresenceService presenceService
    ) {
        this.chatRequestRepository = chatRequestRepository;
        this.chatMessageRepository = chatMessageRepository;
        this.typingStatusService = typingStatusService;
        this.presenceService = presenceService;
    }

    @Transactional
    public ChatMessagesPageResponse getMessages(
        UserAccount currentUser,
        Long friendId,
        Long afterId,
        Long beforeId
    ) {
        ChatRequest chatRequest = requireAcceptedConnection(currentUser.getId(), friendId);

        List<ChatMessage> messages;
        boolean hasMoreOlder = false;
        if (beforeId != null && beforeId > 0) {
            messages = chatMessageRepository.findOlderByChatRequestId(
                chatRequest.getId(), beforeId, PageRequest.of(0, MESSAGE_FETCH_SIZE)
            );
            hasMoreOlder = trimExtraAndReverse(messages);
        } else if (afterId != null && afterId > 0) {
            messages = chatMessageRepository.findNewerByChatRequestId(
                chatRequest.getId(), afterId, PageRequest.of(0, MESSAGE_PAGE_SIZE)
            );
        } else {
            messages = chatMessageRepository.findLatestByChatRequestId(
                chatRequest.getId(), PageRequest.of(0, MESSAGE_FETCH_SIZE)
            );
            hasMoreOlder = trimExtraAndReverse(messages);
        }

        boolean hasUndeliveredIncoming = messages.stream()
            .anyMatch(msg ->
                !msg.getSender().getId().equals(currentUser.getId()) && msg.getDeliveredAt() == null
            );
        if (hasUndeliveredIncoming) {
            chatMessageRepository.markConversationDelivered(
                chatRequest.getId(), currentUser.getId(), Instant.now()
            );
        }

        long deliveredUpToId = 0L;
        long readUpToId = 0L;
        List<Object[]> watermarks = chatMessageRepository.findReceiptWatermarks(
            chatRequest.getId(), currentUser.getId()
        );
        if (!watermarks.isEmpty()) {
            Object[] row = watermarks.get(0);
            if (row[0] != null) deliveredUpToId = ((Number) row[0]).longValue();
            if (row[1] != null) readUpToId = ((Number) row[1]).longValue();
        }

        boolean peerTyping = typingStatusService.isDirectPeerTyping(chatRequest.getId(), friendId);
        PresenceStatus peerStatus = presenceService.resolveStatus(friendId);
        return new ChatMessagesPageResponse(
            messages.stream().map(ChatMessageResponse::from).toList(),
            deliveredUpToId,
            readUpToId,
            hasMoreOlder,
            peerTyping,
            peerStatus.name()
        );
    }

    private boolean trimExtraAndReverse(List<ChatMessage> descendingMessages) {
        boolean hasMore = descendingMessages.size() > MESSAGE_PAGE_SIZE;
        if (hasMore) {
            descendingMessages.remove(descendingMessages.size() - 1);
        }
        Collections.reverse(descendingMessages);
        return hasMore;
    }

    @Transactional
    public int markRead(UserAccount currentUser, Long friendId, Long upToId) {
        ChatRequest chatRequest = requireAcceptedConnection(currentUser.getId(), friendId);
        Instant now = Instant.now();
        if (upToId != null && upToId > 0) {
            return chatMessageRepository.markUnreadInConversationUpTo(
                chatRequest.getId(), currentUser.getId(), upToId, now
            );
        }
        return chatMessageRepository.markAllUnreadInConversation(chatRequest.getId(), currentUser.getId(), now);
    }

    @Transactional
    public ChatMessageResponse sendMessage(
        UserAccount currentUser,
        Long friendId,
        SendMessageRequest request
    ) {
        ChatRequest chatRequest = requireAcceptedConnection(currentUser.getId(), friendId);
        ChatMessage replyTo = resolveReplyTarget(chatRequest, request.replyToMessageId());
        ChatMessage saved = chatMessageRepository.save(
            new ChatMessage(chatRequest, currentUser, request.content(), replyTo, Instant.now())
        );
        typingStatusService.clearDirectTyping(chatRequest.getId(), currentUser.getId());
        presenceService.markOnline(currentUser.getId());
        return ChatMessageResponse.from(saved);
    }

    @Transactional(readOnly = true)
    public void updateTypingStatus(UserAccount currentUser, Long friendId, boolean typing) {
        ChatRequest chatRequest = requireAcceptedConnection(currentUser.getId(), friendId);
        typingStatusService.setDirectTyping(chatRequest.getId(), currentUser.getId(), typing);
        if (typing) {
            presenceService.markOnline(currentUser.getId());
        }
    }

    private ChatMessage resolveReplyTarget(ChatRequest chatRequest, Long replyToMessageId) {
        if (replyToMessageId == null) return null;
        if (replyToMessageId <= 0) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Invalid reply message ID.");
        }
        ChatMessage replyTo = chatMessageRepository.findById(replyToMessageId)
            .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Reply target message not found."));
        if (!replyTo.getChatRequest().getId().equals(chatRequest.getId())) {
            throw new ApiException(HttpStatus.FORBIDDEN, "You can only reply to messages in this conversation.");
        }
        return replyTo;
    }

    private ChatRequest requireAcceptedConnection(Long currentUserId, Long friendId) {
        if (friendId == null || friendId <= 0 || friendId.equals(currentUserId)) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Invalid friend user ID.");
        }
        long lowId = Math.min(currentUserId, friendId);
        long highId = Math.max(currentUserId, friendId);
        ChatRequest chatRequest = chatRequestRepository.findByUserLowIdAndUserHighId(lowId, highId)
            .orElseThrow(() -> new ApiException(
                HttpStatus.FORBIDDEN,
                "You can only chat after a chat request has been accepted."
            ));
        if (chatRequest.getStatus() != ChatRequestStatus.ACCEPTED) {
            throw new ApiException(HttpStatus.FORBIDDEN, "You can only chat after the chat request is accepted.");
        }
        return chatRequest;
    }
}
