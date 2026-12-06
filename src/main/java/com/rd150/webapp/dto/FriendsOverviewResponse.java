package com.rd150.webapp.dto;

import java.util.List;

public record FriendsOverviewResponse(
    List<ChatRequestSummary> incoming,
    List<ChatRequestSummary> outgoing,
    List<FriendSummary> friends
) {
}
