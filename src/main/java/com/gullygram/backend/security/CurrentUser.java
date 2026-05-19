package com.gullygram.backend.security;

import com.gullygram.backend.entity.User;
import com.gullygram.backend.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Component;

import java.util.Optional;
import java.util.UUID;

@Component
@RequiredArgsConstructor
public class CurrentUser {

    private final UserRepository userRepository;

    public UUID getUserId() {
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        if (authentication != null && authentication.getPrincipal() instanceof UUID) {
            return (UUID) authentication.getPrincipal();
        }
        throw new RuntimeException("User not authenticated");
    }

    public User getCurrentUserEntity() {
        UUID userId = getUserId();
        return userRepository.findById(userId)
                .orElseThrow(() -> new RuntimeException("User not found"));
    }

    /**
     * Returns the current user wrapped in an {@code Optional}, empty for anonymous
     * requests. Use this on endpoints that are public (no auth wall) but want
     * different behaviour for signed-in vs anonymous callers — e.g. surface
     * {@code isMember} on a publicly viewable circle card.
     */
    public Optional<User> getCurrentUserEntityOpt() {
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        if (authentication == null || !(authentication.getPrincipal() instanceof UUID)) {
            return Optional.empty();
        }
        UUID userId = (UUID) authentication.getPrincipal();
        return userRepository.findById(userId);
    }
}
