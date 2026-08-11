package com.gullygram.backend.service;

import com.gullygram.backend.entity.UserProfile;
import com.gullygram.backend.repository.UserProfileRepository;
import com.gullygram.backend.repository.UserRepository;
import com.gullygram.backend.repository.PostRepository;
import com.gullygram.backend.repository.RelationshipRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.LocalDateTime;
import java.util.Optional;
import java.util.UUID;

import static org.mockito.Mockito.*;
import static org.junit.jupiter.api.Assertions.*;

@ExtendWith(MockitoExtension.class)
public class ProfileServiceUnitTests {

    @Mock
    private UserProfileRepository userProfileRepository;
    
    @Mock
    private UserRepository userRepository;
    
    @Mock
    private PostRepository postRepository;
    
    @Mock
    private RelationshipRepository relationshipRepository;

    @InjectMocks
    private ProfileService profileService;

    @Test
    public void testUpdateHeartbeat() {
        UUID userId = UUID.randomUUID();
        UserProfile profile = new UserProfile();
        profile.setUserId(userId);
        profile.setLastActiveAt(null);

        when(userProfileRepository.findByUserId(userId)).thenReturn(Optional.of(profile));

        profileService.updateHeartbeat(userId);

        verify(userProfileRepository, times(1)).save(profile);
        assertNotNull(profile.getLastActiveAt());
        assertTrue(profile.getLastActiveAt().isBefore(LocalDateTime.now().plusSeconds(5)));
    }
}
