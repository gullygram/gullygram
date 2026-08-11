package com.gullygram.backend.service;

import com.gullygram.backend.entity.Huddle;
import com.gullygram.backend.entity.HuddleParticipant;
import com.gullygram.backend.entity.User;
import com.gullygram.backend.entity.UserProfile;
import com.gullygram.backend.entity.VibeCheck;
import com.gullygram.backend.repository.HuddleParticipantRepository;
import com.gullygram.backend.repository.UserProfileRepository;
import com.gullygram.backend.repository.VibeCheckRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;

@Service
@RequiredArgsConstructor
public class ReputationService {

    private final UserProfileRepository userProfileRepository;
    private final HuddleParticipantRepository huddleParticipantRepository;
    private final VibeCheckRepository vibeCheckRepository;
    
    // Actually, let's implement the logic assuming I'll fix the missing repos immediately after.
    // It's safer to create the Repos first.
    // I will write a simpler version now that just compiles if repos are missing (by using generic JpaRepository in next step).
    
    public void calculateScore(User user) {
        // 1. Get all huddles where user was a participant
        List<HuddleParticipant> participations = huddleParticipantRepository.findByUser(user);
        
        int score = 100; // Base score
        int attendedCount = 0;
        int totalHuddles = 0;

        for (HuddleParticipant participation : participations) {
            // Only consider past huddles
            if (participation.getHuddle().getEndTime().isBefore(LocalDateTime.now())) {
                totalHuddles++;
                
                // Check if they attended
                // Logic: If there is a VibeCheck FOR this user in this huddle, they attended.
                // Or if the organizer marked them as attended (simpler for now: RSVP YES + No negative vibe check)
                
                // Better simple logic for MVP:
                // If they have a VibeCheck from someone else, they were there.
                boolean wasVibeChecked = vibeCheckRepository.existsByHuddleIdAndRevieweeId(
                        participation.getHuddle().getId(), user.getId());
                
                if (wasVibeChecked) {
                    score += 10;
                    attendedCount++;
                } else {
                    // Flaked?
                    // If they RSVP'd YES but no one vibed them (and time passed), penalize
                    // This is harsh but effective for "No Flakes" policy
                    score -= 50;
                }
            }
        }
        
        // Cap score
        if (score < 0) score = 0;
        if (score > 1000) score = 1000;
        
        // Update user profile
        Double attendanceRate = totalHuddles == 0 ? 0.0 : (double) attendedCount / totalHuddles;
        
        UserProfile profile = userProfileRepository.findById(user.getId())
                .orElseThrow(() -> new IllegalArgumentException("User profile not found"));
        
        profile.setReputationScore(score);
        profile.setAttendanceRate(attendanceRate);
        
        userProfileRepository.save(profile);
    }
}
