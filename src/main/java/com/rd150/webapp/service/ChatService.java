package com.rd150.webapp.service;

import com.rd150.webapp.dto.ChatMessageResponse;
import com.rd150.webapp.dto.ChatMessagesPageResponse;
import com.rd150.webapp.dto.SendMessageRequest;
import com.rd150.webapp.model.ChatMessage;
import com.rd150.webapp.model.ChatRequest;
import com.rd150.webapp.model.ChatRequestStatus;
import com.rd150.webapp.model.UserAccount;
import com.rd150.webapp.repository.ChatMessageRepository;
import com.rd150.webapp.repository.ChatRequestRepository;
import java.time.Instant;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class ChatService {

    private final ChatRequestRepository chatRequestRepository;
    private final ChatMessageRepository chatMessageRepository;

    public ChatService(
        ChatRequestRepository chatRequestRepository,
        ChatMessageRepository chatMessageRepository
    ) {
        this.chatRequestRepository = chatRequestRepository;
        this.chatMessageRepository = chatMessageRepository;
    }

    /**
     * Fetch messages with an accepted friend, record delivery for incoming messages,
     * and return receipt watermarks for the caller's outgoing messages.
     */
    @Transactional
    public ChatMessagesPageResponse getMessages(
        UserAccount currentUser,
        Long friendId,
        Long afterId
    ) {
        ChatRequest chatRequest = requireAcceptedConnection(currentUser.getId(), friendId);
        chatMessageRepository.markConversationDelivered(
            chatRequest.getId(),
            currentUser.getId(),
            Instant.now()
        );

        List<ChatMessage> messages =
            afterId != null && afterId > 0
                ? chatMessageRepository.findByChatRequestIdAndIdGreaterThanOrderByIdAsc(
                    chatRequest.getId(),
                    afterId
                )
                : chatMessageRepository.findByChatRequestIdOrderByIdAsc(chatRequest.getId());

        Long deliveredUpToId = chatMessageRepository.findMaxDeliveredId(
            chatRequest.getId(),
            currentUser.getId()
        );
        Long readUpToId = chatMessageRepository.findMaxReadId(
            chatRequest.getId(),
            currentUser.getId()
        );

        return new ChatMessagesPageResponse(
            messages.stream().map(ChatMessageResponse::from).toList(),
            deliveredUpToId,
            readUpToId
        );
    }

    /**
     * Mark incoming messages from the accepted friend as read (and delivered if not already).
     */
    @Transactional
    public int markRead(UserAccount currentUser, Long friendId, Long upToId) {
        ChatRequest chatRequest = requireAcceptedConnection(currentUser.getId(), friendId);
        Instant now = Instant.now();
        if (upToId != null && upToId > 0) {
            return chatMessageRepository.markUnreadInConversationUpTo(
                chatRequest.getId(),
                currentUser.getId(),
                upToId,
                now
            );
        }
        return chatMessageRepository.markAllUnreadInConversation(
            chatRequest.getId(),
            currentUser.getId(),
            now
        );
    }

    /**
     * Persist a new chat message sent to an accepted friend.
     */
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
        return ChatMessageResponse.from(saved);
    }

    private ChatMessage resolveReplyTarget(ChatRequest chatRequest, Long replyToMessageId) {
        if (replyToMessageId == null) {
            return null;
        }
        if (replyToMessageId <= 0) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Invalid reply message ID.");
        }
        ChatMessage replyTo = chatMessageRepository
            .findById(replyToMessageId)
            .orElseThrow(() ->
                new ApiException(HttpStatus.NOT_FOUND, "Reply target message not found.")
            );
        if (!replyTo.getChatRequest().getId().equals(chatRequest.getId())) {
            throw new ApiException(
                HttpStatus.FORBIDDEN,
                "You can only reply to messages in this conversation."
            );
        }
        return replyTo;
    }

    private ChatRequest requireAcceptedConnection(Long currentUserId, Long friendId) {
        if (friendId == null || friendId <= 0 || friendId.equals(currentUserId)) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Invalid friend user ID.");
        }

        long lowId = Math.min(currentUserId, friendId);
        long highId = Math.max(currentUserId, friendId);

        ChatRequest chatRequest = chatRequestRepository
            .findByUserLowIdAndUserHighId(lowId, highId)
            .orElseThrow(() ->
                new ApiException(
                    HttpStatus.FORBIDDEN,
                    "You can only chat after a chat request has been accepted."
                )
            );

        if (chatRequest.getStatus() != ChatRequestStatus.ACCEPTED) {
            throw new ApiException(
                HttpStatus.FORBIDDEN,
                "You can only chat after the chat request is accepted."
            );
        }

        return chatRequest;
    }
}
