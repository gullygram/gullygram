package com.gullygram.backend.service.impl;

import com.gullygram.backend.dto.response.AuthorView;
import com.gullygram.backend.dto.response.PostResponse;
import com.gullygram.backend.dto.response.UserSummary;
import com.gullygram.backend.entity.Circle;
import com.gullygram.backend.entity.Huddle;
import com.gullygram.backend.entity.Post;
import com.gullygram.backend.entity.User;
import com.gullygram.backend.entity.UserProfile;
import com.gullygram.backend.repository.CircleRepository;
import com.gullygram.backend.repository.HuddleRepository;
import com.gullygram.backend.repository.PostRepository;
import com.gullygram.backend.repository.UserProfileRepository;
import com.gullygram.backend.repository.UserRepository;
import com.gullygram.backend.service.FeedService;
import com.gullygram.backend.service.RelationshipService;
import com.gullygram.backend.service.SearchService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.stream.Collectors;

import java.util.Objects; // Added import

@Service
@RequiredArgsConstructor
@Slf4j
public class SearchServiceImpl implements SearchService {

    private final UserProfileRepository userProfileRepository;
    private final UserRepository userRepository;
    private final PostRepository postRepository;
    private final RelationshipService relationshipService;
    private final CircleRepository circleRepository;
    private final HuddleRepository huddleRepository;

    @Override
    @Transactional(readOnly = true)
    public List<UserSummary> searchUsers(String query, UUID currentUserId) {
        if (query == null || query.trim().length() < 2) {
            return new ArrayList<>();
        }

        List<UserProfile> profiles = userProfileRepository.searchUsers(query.trim());
        
        return profiles.stream()
                .filter(p -> p.getUser() != null && !p.getUser().getId().equals(currentUserId)) // Exclude self and verify user exists
                .map(p -> convertToUserSummary(p, currentUserId))
                .filter(Objects::nonNull)
                .collect(Collectors.toList());
    }

    @Override
    @Transactional(readOnly = true)
    public List<Circle> searchCircles(String query, UUID currentUserId) {
        if (query == null || query.trim().length() < 2) {
            return new ArrayList<>();
        }
        return circleRepository.searchCircles(query.trim());
    }

    @Override
    @Transactional(readOnly = true)
    public List<Huddle> searchHuddles(String query, UUID currentUserId) {
        if (query == null || query.trim().length() < 2) {
            return new ArrayList<>();
        }
        return huddleRepository.searchHuddles(query.trim());
    }

    private UserSummary convertToUserSummary(UserProfile profile, UUID currentUserId) {
        if (profile == null) return null;
        try {
            // Use getUserId() which is field-based, safer than traversing to User
            UUID userId = profile.getUserId();
            
            // Still check user existence if needed, but we can survive without it for some fields
            if (profile.getUser() == null) {
                log.warn("Search: Profile {} has null User entity, but proceeding with ID if possible", userId);
            }
            
            boolean isFriend = relationshipService.areFriends(currentUserId, userId);
            
            return UserSummary.builder()
                    .userId(userId)
                    .alias(profile.getAlias())
                    .realName(isFriend ? profile.getRealName() : null)
                    .realAvatarUrl(isFriend ? profile.getAvatarUrlReal() : null)
                    .avatarUrl(profile.getAvatarUrlAlias())
                    .isFriend(isFriend)
                    .trustLevel(profile.getTrustLevel())
                    .build();
        } catch (Exception e) {
            log.error("Error converting profile {}: {}", profile.getUserId(), e.getMessage());
            return null;
        }
    }
}
