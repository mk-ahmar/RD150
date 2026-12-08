package com.rd150.webapp.service;

import com.rd150.webapp.dto.AddGroupMembersRequest;
import com.rd150.webapp.dto.CreateGroupRequest;
import com.rd150.webapp.dto.GroupDetailResponse;
import com.rd150.webapp.dto.GroupMemberResponse;
import com.rd150.webapp.dto.GroupMessageResponse;
import com.rd150.webapp.dto.GroupMessagesPageResponse;
import com.rd150.webapp.dto.GroupSummaryResponse;
import com.rd150.webapp.dto.RenameGroupRequest;
import com.rd150.webapp.dto.SendMessageRequest;
import com.rd150.webapp.dto.TypingUserResponse;
import com.rd150.webapp.dto.UpdateGroupMessagingRequest;
import com.rd150.webapp.model.ChatGroup;
import com.rd150.webapp.model.ChatRequest;
import com.rd150.webapp.model.ChatRequestStatus;
import com.rd150.webapp.model.GroupMember;
import com.rd150.webapp.model.GroupMemberRole;
import com.rd150.webapp.model.GroupMessage;
import com.rd150.webapp.model.PresenceStatus;
import com.rd150.webapp.model.UserAccount;
import com.rd150.webapp.repository.ChatGroupRepository;
import com.rd150.webapp.repository.ChatRequestRepository;
import com.rd150.webapp.repository.GroupMemberRepository;
import com.rd150.webapp.repository.GroupMessageRepository;
import com.rd150.webapp.repository.UserAccountRepository;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import org.springframework.data.domain.PageRequest;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class GroupService {

    private static final int MESSAGE_PAGE_SIZE = 100;
    private static final int MESSAGE_FETCH_SIZE = MESSAGE_PAGE_SIZE + 1;

    private final ChatGroupRepository chatGroupRepository;
    private final GroupMemberRepository groupMemberRepository;
    private final GroupMessageRepository groupMessageRepository;
    private final ChatRequestRepository chatRequestRepository;
    private final UserAccountRepository userRepository;
    private final TypingStatusService typingStatusService;
    private final PresenceService presenceService;

    public GroupService(ChatGroupRepository chatGroupRepository, GroupMemberRepository groupMemberRepository,
        GroupMessageRepository groupMessageRepository, ChatRequestRepository chatRequestRepository,
        UserAccountRepository userRepository, TypingStatusService typingStatusService,
        PresenceService presenceService) {
        this.chatGroupRepository = chatGroupRepository;
        this.groupMemberRepository = groupMemberRepository;
        this.groupMessageRepository = groupMessageRepository;
        this.chatRequestRepository = chatRequestRepository;
        this.userRepository = userRepository;
        this.typingStatusService = typingStatusService;
        this.presenceService = presenceService;
    }

    @Transactional(readOnly = true)
    public List<GroupSummaryResponse> listGroups(UserAccount currentUser) {
        List<GroupMember> memberships = groupMemberRepository.findAllByUserIdWithGroup(currentUser.getId());
        if (memberships.isEmpty()) return List.of();

        List<Long> groupIds = memberships.stream().map(m -> m.getGroup().getId()).toList();
        Map<Long, Long> memberCounts = new HashMap<>();
        for (Object[] row : groupMemberRepository.countMembersByGroupIds(groupIds)) {
            memberCounts.put((Long) row[0], (Long) row[1]);
        }
        Map<Long, GroupMessage> latestMessages = new HashMap<>();
        for (GroupMessage message : groupMessageRepository.findLatestForGroups(groupIds)) {
            latestMessages.put(message.getGroup().getId(), message);
        }

        return memberships.stream().map(membership -> toSummary(
                membership,
                memberCounts.getOrDefault(membership.getGroup().getId(), 0L),
                Optional.ofNullable(latestMessages.get(membership.getGroup().getId())),
                typingStatusService.getGroupTypers(membership.getGroup().getId(), currentUser.getId())
            ))
            .sorted(Comparator.comparing(
                (GroupSummaryResponse g) -> g.lastMessageAt() != null ? g.lastMessageAt() : g.createdAt(),
                Comparator.reverseOrder()
            )).toList();
    }

    @Transactional
    public GroupDetailResponse createGroup(UserAccount creator, CreateGroupRequest request) {
        Set<Long> friendIds = new LinkedHashSet<>();
        if (request.memberIds() != null) {
            for (Long memberId : request.memberIds()) {
                if (memberId == null || memberId <= 0) throw new ApiException(HttpStatus.BAD_REQUEST, "Invalid friend user ID.");
                if (!memberId.equals(creator.getId())) friendIds.add(memberId);
            }
        }
        List<UserAccount> acceptedFriends = new ArrayList<>();
        for (Long friendId : friendIds) acceptedFriends.add(requireAcceptedFriend(creator.getId(), friendId));

        Instant now = Instant.now();
        ChatGroup group = chatGroupRepository.saveAndFlush(new ChatGroup(request.name(), creator, now));
        GroupMember creatorMember = groupMemberRepository.save(new GroupMember(group, creator, GroupMemberRole.ADMIN, now));
        List<GroupMember> allMembers = new ArrayList<>();
        allMembers.add(creatorMember);
        for (UserAccount friend : acceptedFriends) {
            allMembers.add(groupMemberRepository.save(new GroupMember(group, friend, GroupMemberRole.MEMBER, now)));
        }
        groupMemberRepository.flush();
        return toGroupDetail(group, creatorMember, allMembers);
    }

    @Transactional(readOnly = true)
    public GroupDetailResponse getGroupDetail(UserAccount currentUser, Long groupId) {
        GroupMember actorMember = requireMembership(groupId, currentUser.getId());
        return buildGroupDetail(actorMember.getGroup(), actorMember);
    }

    @Transactional
    public GroupDetailResponse addMembers(UserAccount actor, Long groupId, AddGroupMembersRequest request) {
        GroupMember actorMember = requireAdmin(groupId, actor.getId(), "Only group admins can add participants.");
        ChatGroup group = actorMember.getGroup();
        Set<Long> candidateIds = new LinkedHashSet<>();
        for (Long userId : request.userIds()) {
            if (userId == null || userId <= 0) throw new ApiException(HttpStatus.BAD_REQUEST, "Invalid participant user ID.");
            candidateIds.add(userId);
        }
        List<UserAccount> toAdd = new ArrayList<>();
        for (Long targetUserId : candidateIds) {
            if (groupMemberRepository.findByGroupIdAndUserId(group.getId(), targetUserId).isPresent()) {
                throw new ApiException(HttpStatus.CONFLICT, "User is already a participant in this group.");
            }
            toAdd.add(requireAcceptedFriend(actor.getId(), targetUserId));
        }
        Instant now = Instant.now();
        for (UserAccount targetUser : toAdd) {
            groupMemberRepository.save(new GroupMember(group, targetUser, GroupMemberRole.MEMBER, now));
        }
        groupMemberRepository.flush();
        return buildGroupDetail(group, actorMember);
    }

    @Transactional
    public GroupDetailResponse promoteToAdmin(UserAccount actor, Long groupId, Long targetUserId) {
        GroupMember actorMember = requireAdmin(groupId, actor.getId(), "Only group admins can make participants admin.");
        GroupMember targetMember = requireTargetMember(groupId, targetUserId);
        if (targetMember.getRole() != GroupMemberRole.ADMIN) {
            targetMember.setRole(GroupMemberRole.ADMIN);
            groupMemberRepository.saveAndFlush(targetMember);
        }
        return buildGroupDetail(actorMember.getGroup(), actorMember);
    }

    @Transactional
    public GroupDetailResponse demoteFromAdmin(UserAccount actor, Long groupId, Long targetUserId) {
        GroupMember actorMember = requireAdmin(groupId, actor.getId(), "Only group admins can remove admin access.");
        if (targetUserId != null && targetUserId.equals(actor.getId())) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "You cannot remove your own admin access.");
        }
        ChatGroup group = actorMember.getGroup();
        GroupMember targetMember = requireTargetMember(group.getId(), targetUserId);
        if (targetMember.getUser().getId().equals(group.getCreatedBy().getId())) {
            throw new ApiException(HttpStatus.FORBIDDEN, "The group creator cannot be removed from the admin role.");
        }
        if (targetMember.getRole() == GroupMemberRole.ADMIN) {
            if (groupMemberRepository.countByGroupIdAndRole(group.getId(), GroupMemberRole.ADMIN) <= 1) {
                throw new ApiException(HttpStatus.BAD_REQUEST, "At least one admin must remain in the group.");
            }
            targetMember.setRole(GroupMemberRole.MEMBER);
            groupMemberRepository.saveAndFlush(targetMember);
        }
        return buildGroupDetail(group, actorMember);
    }

    @Transactional
    public GroupDetailResponse removeParticipant(UserAccount actor, Long groupId, Long targetUserId) {
        GroupMember actorMember = requireAdmin(groupId, actor.getId(), "Only group admins can remove participants.");
        if (targetUserId != null && targetUserId.equals(actor.getId())) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "You cannot remove yourself from the group.");
        }
        ChatGroup group = actorMember.getGroup();
        GroupMember targetMember = requireTargetMember(group.getId(), targetUserId);
        if (targetMember.getUser().getId().equals(group.getCreatedBy().getId())) {
            throw new ApiException(HttpStatus.FORBIDDEN, "The group creator cannot be removed from the group.");
        }
        groupMemberRepository.delete(targetMember);
        groupMemberRepository.flush();
        typingStatusService.clearGroupTyping(group.getId(), targetUserId);
        return buildGroupDetail(group, actorMember);
    }

    @Transactional
    public GroupDetailResponse renameGroup(UserAccount actor, Long groupId, RenameGroupRequest request) {
        GroupMember actorMember = requireAdmin(groupId, actor.getId(), "Only group admins can rename the group.");
        ChatGroup group = actorMember.getGroup();
        group.setName(request.name());
        chatGroupRepository.saveAndFlush(group);
        return buildGroupDetail(group, actorMember);
    }

    @Transactional
    public GroupDetailResponse updateMessaging(UserAccount actor, Long groupId, UpdateGroupMessagingRequest request) {
        GroupMember actorMember = requireAdmin(groupId, actor.getId(), "Only group admins can allow or revoke group messaging.");
        ChatGroup group = actorMember.getGroup();
        group.setMessagingAllowed(request.messagingAllowed());
        chatGroupRepository.saveAndFlush(group);
        return buildGroupDetail(group, actorMember);
    }

    @Transactional(readOnly = true)
    public GroupMessagesPageResponse getMessages(UserAccount currentUser, Long groupId, Long afterId, Long beforeId) {
        GroupMember actorMember = requireMembership(groupId, currentUser.getId());
        ChatGroup group = actorMember.getGroup();
        List<GroupMessage> messages;
        boolean hasMoreOlder = false;
        if (beforeId != null && beforeId > 0) {
            messages = groupMessageRepository.findOlderByGroupId(group.getId(), beforeId, PageRequest.of(0, MESSAGE_FETCH_SIZE));
            hasMoreOlder = trimExtraAndReverse(messages);
        } else if (afterId != null && afterId > 0) {
            messages = groupMessageRepository.findNewerByGroupId(group.getId(), afterId, PageRequest.of(0, MESSAGE_PAGE_SIZE));
        } else {
            messages = groupMessageRepository.findLatestByGroupId(group.getId(), PageRequest.of(0, MESSAGE_FETCH_SIZE));
            hasMoreOlder = trimExtraAndReverse(messages);
        }

        Set<Long> senderIds = new LinkedHashSet<>();
        for (GroupMessage message : messages) senderIds.add(message.getSender().getId());
        Map<Long, String> rolesByUserId = new HashMap<>();
        if (!senderIds.isEmpty()) {
            for (GroupMember member : groupMemberRepository.findByGroupIdAndUserIdIn(group.getId(), senderIds)) {
                rolesByUserId.put(member.getUser().getId(), member.getRole().name());
            }
        }
        List<GroupMessageResponse> responseMessages = messages.stream()
            .map(msg -> GroupMessageResponse.from(msg, rolesByUserId.getOrDefault(msg.getSender().getId(), "FORMER_MEMBER")))
            .toList();
        return new GroupMessagesPageResponse(
            responseMessages, group.isMessagingAllowed(), actorMember.getRole().name(),
            (int) groupMemberRepository.countByGroupId(group.getId()), hasMoreOlder,
            typingStatusService.getGroupTypers(group.getId(), currentUser.getId())
        );
    }

    private boolean trimExtraAndReverse(List<GroupMessage> descendingMessages) {
        boolean hasMore = descendingMessages.size() > MESSAGE_PAGE_SIZE;
        if (hasMore) descendingMessages.remove(descendingMessages.size() - 1);
        Collections.reverse(descendingMessages);
        return hasMore;
    }

    @Transactional
    public GroupMessageResponse sendMessage(UserAccount currentUser, Long groupId, SendMessageRequest request) {
        GroupMember actorMember = requireMembership(groupId, currentUser.getId());
        ChatGroup group = actorMember.getGroup();
        if (!group.isMessagingAllowed() && !actorMember.isAdmin()) {
            throw new ApiException(HttpStatus.FORBIDDEN, "Messaging in this group is currently restricted to admins.");
        }
        GroupMessage replyTo = resolveReplyTarget(group, request.replyToMessageId());
        GroupMessage saved = groupMessageRepository.save(
            new GroupMessage(group, currentUser, request.content(), replyTo, Instant.now())
        );
        typingStatusService.clearGroupTyping(group.getId(), currentUser.getId());
        presenceService.markOnline(currentUser.getId());
        return GroupMessageResponse.from(saved, actorMember.getRole().name());
    }

    @Transactional(readOnly = true)
    public void updateTypingStatus(UserAccount currentUser, Long groupId, boolean typing) {
        GroupMember actorMember = requireMembership(groupId, currentUser.getId());
        ChatGroup group = actorMember.getGroup();
        if (typing && !group.isMessagingAllowed() && !actorMember.isAdmin()) {
            throw new ApiException(
                HttpStatus.FORBIDDEN,
                "Messaging in this group is currently restricted to admins."
            );
        }
        typingStatusService.setGroupTyping(group.getId(), currentUser, typing);
        if (typing) {
            presenceService.markOnline(currentUser.getId());
        }
    }

    private GroupMessage resolveReplyTarget(ChatGroup group, Long replyToMessageId) {
        if (replyToMessageId == null) return null;
        if (replyToMessageId <= 0) throw new ApiException(HttpStatus.BAD_REQUEST, "Invalid reply message ID.");
        GroupMessage replyTo = groupMessageRepository.findById(replyToMessageId)
            .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Reply target message not found."));
        if (!replyTo.getGroup().getId().equals(group.getId())) {
            throw new ApiException(HttpStatus.FORBIDDEN, "You can only reply to messages in this group.");
        }
        return replyTo;
    }

    private GroupMember requireMembership(Long groupId, Long userId) {
        if (groupId == null || groupId <= 0) throw new ApiException(HttpStatus.BAD_REQUEST, "Invalid group ID.");
        ChatGroup group = chatGroupRepository.findById(groupId)
            .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Group not found."));
        return groupMemberRepository.findByGroupIdAndUserId(group.getId(), userId)
            .orElseThrow(() -> new ApiException(HttpStatus.FORBIDDEN, "You are not a participant of this group."));
    }

    private GroupMember requireAdmin(Long groupId, Long userId, String forbiddenMessage) {
        GroupMember member = requireMembership(groupId, userId);
        if (!member.isAdmin()) throw new ApiException(HttpStatus.FORBIDDEN, forbiddenMessage);
        return member;
    }

    private GroupMember requireTargetMember(Long groupId, Long targetUserId) {
        if (targetUserId == null || targetUserId <= 0) throw new ApiException(HttpStatus.BAD_REQUEST, "Invalid participant user ID.");
        return groupMemberRepository.findByGroupIdAndUserId(groupId, targetUserId)
            .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Participant not found in this group."));
    }

    private UserAccount requireAcceptedFriend(Long actorId, Long targetUserId) {
        UserAccount target = userRepository.findById(targetUserId)
            .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Friend account not found."));
        if (target.getUsername() == null || target.getUsername().isBlank()) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Friend has not completed username setup.");
        }
        long lowId = Math.min(actorId, targetUserId);
        long highId = Math.max(actorId, targetUserId);
        ChatRequest connection = chatRequestRepository.findByUserLowIdAndUserHighId(lowId, highId)
            .orElseThrow(() -> new ApiException(HttpStatus.FORBIDDEN, "You can only add accepted friends to a group."));
        if (connection.getStatus() != ChatRequestStatus.ACCEPTED) {
            throw new ApiException(HttpStatus.FORBIDDEN, "You can only add accepted friends to a group.");
        }
        return target;
    }

    private GroupSummaryResponse toSummary(GroupMember membership, long memberCount, Optional<GroupMessage> lastMsg, List<TypingUserResponse> typingUsers) {
        ChatGroup group = membership.getGroup();
        return new GroupSummaryResponse(
            group.getId(), group.getName(), group.getCreatedBy().getId(), group.isMessagingAllowed(),
            membership.getRole().name(), (int) memberCount,
            lastMsg.map(GroupMessage::getContent).orElse(null),
            lastMsg.map(m -> m.getSender().getId()).orElse(null),
            lastMsg.map(m -> m.getSender().getUsername()).orElse(null),
            lastMsg.map(m -> m.getSender().getFullName()).orElse(null),
            lastMsg.map(GroupMessage::getCreatedAt).orElse(null), group.getCreatedAt(), typingUsers
        );
    }

    private GroupDetailResponse buildGroupDetail(ChatGroup group, GroupMember actorMember) {
        return toGroupDetail(group, actorMember, groupMemberRepository.findByGroupIdOrderByJoinedAtAscIdAsc(group.getId()));
    }

    private GroupDetailResponse toGroupDetail(ChatGroup group, GroupMember actorMember, List<GroupMember> members) {
        Long creatorId = group.getCreatedBy().getId();
        Map<Long, PresenceStatus> statuses = presenceService.resolveStatuses(
            members.stream().map(m -> m.getUser().getId()).toList()
        );
        List<GroupMemberResponse> memberResponses = members.stream()
            .sorted(Comparator.comparing((GroupMember m) -> !m.getUser().getId().equals(creatorId))
                .thenComparing(m -> !m.isAdmin())
                .thenComparing(GroupMember::getJoinedAt)
                .thenComparing(GroupMember::getId))
            .map(member -> GroupMemberResponse.from(
                member,
                creatorId,
                statuses.getOrDefault(member.getUser().getId(), PresenceStatus.OFFLINE)
            )).toList();
        return new GroupDetailResponse(
            group.getId(), group.getName(), creatorId, group.isMessagingAllowed(), actorMember.getRole().name(),
            memberResponses.size(), group.getCreatedAt(), memberResponses
        );
    }
}
