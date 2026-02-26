package com.gullygram.backend.service;

import com.gullygram.backend.dto.response.PostResponse;
import com.gullygram.backend.dto.response.UserSummary;
import com.gullygram.backend.entity.Post;
import com.gullygram.backend.entity.UserProfile;

import java.util.List;
import java.util.UUID;

public interface SearchService {
    List<UserSummary> searchUsers(String query, UUID currentUserId);
    List<com.gullygram.backend.entity.Huddle> searchHuddles(String query, UUID currentUserId);
    List<com.gullygram.backend.entity.Circle> searchCircles(String query, UUID currentUserId);
}
