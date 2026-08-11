package com.gullygram.backend.service;

import com.gullygram.backend.dto.response.AuthorView;
import com.gullygram.backend.entity.User;
import com.gullygram.backend.entity.UserProfile;
import com.gullygram.backend.repository.RelationshipRepository;
import com.gullygram.backend.repository.UserProfileRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.LocalDateTime;
import java.util.UUID;

import static org.mockito.Mockito.*;
import static org.junit.jupiter.api.Assertions.*;

@ExtendWith(MockitoExtension.class)
public class AuthorViewServiceUnitTests {

    @Mock
    private RelationshipRepository relationshipRepository;
    
    @Mock
    private UserProfileRepository userProfileRepository;

    @InjectMocks
    private AuthorViewService authorViewService;

    @Test
    public void testBuildAuthorView_IncludesLastActiveAt() {
        UUID viewerId = UUID.randomUUID();
        UUID authorId = UUID.randomUUID();
        LocalDateTime lastActive = LocalDateTime.now().minusMinutes(5);

        UserProfile profile = UserProfile.builder()
                .userId(authorId)
                .alias("testalias")
                .lastActiveAt(lastActive)
                .build();

        User author = User.builder()
                .id(authorId)
                .email("test@example.com")
                .profile(profile)
                .build();

        AuthorView result = authorViewService.buildAuthorView(viewerId, author);

        assertNotNull(result);
        assertEquals(lastActive, result.getLastActiveAt());
        assertEquals("testalias", result.getAlias());
    }
}
