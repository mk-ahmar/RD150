package com.rd150.webapp.service;

import com.rd150.webapp.dto.ChatRequestSummary;
import com.rd150.webapp.dto.FriendSummary;
import com.rd150.webapp.dto.FriendsOverviewResponse;
import com.rd150.webapp.dto.InputNormalization;
import com.rd150.webapp.dto.PublicUserSummary;
import com.rd150.webapp.dto.UserSearchResult;
import com.rd150.webapp.model.ChatMessage;
import com.rd150.webapp.model.ChatRequest;
import com.rd150.webapp.model.ChatRequestStatus;
import com.rd150.webapp.model.UserAccount;
import com.rd150.webapp.repository.ChatMessageRepository;
import com.rd150.webapp.repository.ChatRequestRepository;
import com.rd150.webapp.repository.UserAccountRepository;
import java.time.Instant;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class FriendService {

    private final UserAccountRepository userRepository;
    private final ChatRequestRepository chatRequestRepository;
    private final ChatMessageRepository chatMessageRepository;

    public FriendService(
        UserAccountRepository userRepository,
        ChatRequestRepository chatRequestRepository,
        ChatMessageRepository chatMessageRepository
    ) {
        this.userRepository = userRepository;
        this.chatRequestRepository = chatRequestRepository;
        this.chatMessageRepository = chatMessageRepository;
    }

    /**
     * Search users with a username matching the query and annotate relationship state.
     */
    @Transactional(readOnly = true)
    public List<UserSearchResult> searchUsers(UserAccount currentUser, String rawQuery) {
        String query = InputNormalization.normalizeUsername(rawQuery);
        if (query == null || query.isBlank()) {
            return List.of();
        }

        List<UserAccount> matches =
            userRepository.findTop12ByUsernameContainingIgnoreCaseAndIdNotAndUsernameIsNotNullOrderByUsernameAsc(
                query,
                currentUser.getId()
            );

        if (matches.isEmpty()) {
            return List.of();
        }

        Map<Long, ChatRequest> byOtherUserId = new HashMap<>();
        for (ChatRequest req : chatRequestRepository.findAllForUser(currentUser.getId())) {
            byOtherUserId.put(req.otherParty(currentUser.getId()).getId(), req);
        }

        return matches.stream()
            .map(candidate -> toSearchResult(currentUser.getId(), candidate, byOtherUserId.get(candidate.getId())))
            .toList();
    }

    /**
     * List incoming pending requests, outgoing pending requests, and accepted friends.
     * Also marks incoming messages from accepted friends as delivered to this user's client.
     */
    @Transactional
    public FriendsOverviewResponse getOverview(UserAccount currentUser) {
        Long myId = currentUser.getId();
        chatMessageRepository.markIncomingDeliveredForUser(myId, Instant.now());

        List<ChatRequestSummary> incoming = chatRequestRepository
            .findByRecipientIdAndStatusOrderByCreatedAtDesc(myId, ChatRequestStatus.PENDING)
            .stream()
            .map(req -> toSummary(req, myId))
            .toList();

        List<ChatRequestSummary> outgoing = chatRequestRepository
            .findBySenderIdAndStatusOrderByCreatedAtDesc(myId, ChatRequestStatus.PENDING)
            .stream()
            .map(req -> toSummary(req, myId))
            .toList();

        List<FriendSummary> friends = chatRequestRepository
            .findAllForUserWithStatus(myId, ChatRequestStatus.ACCEPTED)
            .stream()
            .map(req -> toFriendSummary(req, myId))
            .sorted(
                Comparator.comparing(
                    (FriendSummary f) ->
                        f.lastMessageAt() != null ? f.lastMessageAt() : f.connectedAt(),
                    Comparator.reverseOrder()
                )
            )
            .toList();

        return new FriendsOverviewResponse(incoming, outgoing, friends);
    }

    /**
     * Send a chat request to another user by username, or auto-accept a reverse pending request.
     */
    @Transactional
    public ChatRequestSummary sendRequest(UserAccount sender, String targetUsername) {
        String normalized = InputNormalization.normalizeUsername(targetUsername);
        if (normalized == null || normalized.isBlank()) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Target username is required.");
        }

        UserAccount recipient = userRepository
            .findByUsernameIgnoreCase(normalized)
            .orElseThrow(() ->
                new ApiException(HttpStatus.NOT_FOUND, "No user found with username @" + normalized + ".")
            );

        if (recipient.getId().equals(sender.getId())) {
            throw new ApiException(
                HttpStatus.BAD_REQUEST,
                "You cannot send a chat request to yourself."
            );
        }

        long lowId = Math.min(sender.getId(), recipient.getId());
        long highId = Math.max(sender.getId(), recipient.getId());
        Instant now = Instant.now();

        Optional<ChatRequest> existingOpt = chatRequestRepository.findByUserLowIdAndUserHighId(lowId, highId);
        if (existingOpt.isPresent()) {
            ChatRequest existing = existingOpt.get();
            if (existing.getStatus() == ChatRequestStatus.ACCEPTED) {
                throw new ApiException(
                    HttpStatus.CONFLICT,
                    "You can already chat with @" + recipient.getUsername() + "."
                );
            }
            if (existing.getStatus() == ChatRequestStatus.PENDING) {
                if (existing.getSender().getId().equals(sender.getId())) {
                    throw new ApiException(
                        HttpStatus.CONFLICT,
                        "Chat request already sent to @" + recipient.getUsername() + "."
                    );
                }
                existing.accept(now);
                return toSummary(chatRequestRepository.save(existing), sender.getId());
            }

            existing.reopen(sender, recipient, now);
            return toSummary(chatRequestRepository.save(existing), sender.getId());
        }

        try {
            ChatRequest created = chatRequestRepository.saveAndFlush(
                new ChatRequest(sender, recipient, now)
            );
            return toSummary(created, sender.getId());
        } catch (DataIntegrityViolationException ex) {
            throw new ApiException(HttpStatus.CONFLICT, "Chat request already exists.");
        }
    }

    /**
     * Accept an incoming pending chat request so both users can exchange messages.
     */
    @Transactional
    public ChatRequestSummary acceptRequest(UserAccount actor, Long requestId) {
        ChatRequest request = requirePendingRecipientAction(actor, requestId);
        request.accept(Instant.now());
        return toSummary(chatRequestRepository.save(request), actor.getId());
    }

    /**
     * Decline an incoming pending chat request.
     */
    @Transactional
    public ChatRequestSummary declineRequest(UserAccount actor, Long requestId) {
        ChatRequest request = requirePendingRecipientAction(actor, requestId);
        request.decline(Instant.now());
        return toSummary(chatRequestRepository.save(request), actor.getId());
    }

    /**
     * Cancel an outgoing pending chat request created by the current user.
     */
    @Transactional
    public void cancelRequest(UserAccount actor, Long requestId) {
        ChatRequest request = chatRequestRepository
            .findById(requestId)
            .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Chat request not found."));

        if (!request.getSender().getId().equals(actor.getId())) {
            throw new ApiException(
                HttpStatus.FORBIDDEN,
                "Only the sender can cancel this chat request."
            );
        }
        if (request.getStatus() != ChatRequestStatus.PENDING) {
            throw new ApiException(
                HttpStatus.CONFLICT,
                "Only pending requests can be cancelled."
            );
        }
        chatRequestRepository.delete(request);
    }

    private ChatRequest requirePendingRecipientAction(UserAccount actor, Long requestId) {
        ChatRequest request = chatRequestRepository
            .findById(requestId)
            .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Chat request not found."));

        if (!request.getRecipient().getId().equals(actor.getId())) {
            throw new ApiException(
                HttpStatus.FORBIDDEN,
                "Only the recipient can respond to this chat request."
            );
        }
        if (request.getStatus() != ChatRequestStatus.PENDING) {
            throw new ApiException(
                HttpStatus.CONFLICT,
                "This chat request has already been handled."
            );
        }
        return request;
    }

    private FriendSummary toFriendSummary(ChatRequest req, Long myId) {
        UserAccount friend = req.otherParty(myId);
        Optional<ChatMessage> lastMsg = chatMessageRepository.findTopByChatRequestIdOrderByIdDesc(req.getId());
        Instant connectedAt = req.getRespondedAt() != null ? req.getRespondedAt() : req.getCreatedAt();
        return new FriendSummary(
            req.getId(),
            PublicUserSummary.from(friend),
            lastMsg.map(ChatMessage::getContent).orElse(null),
            lastMsg.map(m -> m.getSender().getId()).orElse(null),
            lastMsg.map(m -> m.getReceiptStatus().name()).orElse(null),
            lastMsg.map(ChatMessage::getCreatedAt).orElse(null),
            connectedAt
        );
    }

    private static UserSearchResult toSearchResult(
        Long myId,
        UserAccount candidate,
        ChatRequest req
    ) {
        String relation = "NONE";
        Long requestId = null;

        if (req != null) {
            if (req.getStatus() == ChatRequestStatus.ACCEPTED) {
                relation = "ACCEPTED";
                requestId = req.getId();
            } else if (req.getStatus() == ChatRequestStatus.PENDING) {
                relation = req.getSender().getId().equals(myId)
                    ? "OUTGOING_PENDING"
                    : "INCOMING_PENDING";
                requestId = req.getId();
            }
        }

        return new UserSearchResult(
            candidate.getId(),
            candidate.getUsername(),
            candidate.getFirstName(),
            candidate.getLastName(),
            candidate.getFullName(),
            relation,
            requestId
        );
    }

    private static ChatRequestSummary toSummary(ChatRequest req, Long viewerId) {
        String direction;
        if (req.getStatus() == ChatRequestStatus.ACCEPTED) {
            direction = "CONNECTED";
        } else if (req.getSender().getId().equals(viewerId)) {
            direction = "OUTGOING";
        } else {
            direction = "INCOMING";
        }

        return new ChatRequestSummary(
            req.getId(),
            req.getStatus().name(),
            direction,
            PublicUserSummary.from(req.otherParty(viewerId)),
            req.getCreatedAt(),
            req.getRespondedAt()
        );
    }
}
