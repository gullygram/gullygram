package com.gullygram.backend.service;

import com.gullygram.backend.dto.request.UpdateSkillRequest;
import com.gullygram.backend.dto.response.SkillProfileResponse;
import com.gullygram.backend.entity.Circle;
import com.gullygram.backend.entity.CircleMember;
import com.gullygram.backend.entity.StudentSkillProfile;
import com.gullygram.backend.entity.User;
import com.gullygram.backend.repository.CircleMemberRepository;
import com.gullygram.backend.repository.CircleRepository;
import com.gullygram.backend.repository.StudentSkillProfileRepository;
import com.gullygram.backend.repository.UserRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.web.server.ResponseStatusException;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class SkillServiceTest {

    @Mock private StudentSkillProfileRepository profileRepository;
    @Mock private CircleRepository circleRepository;
    @Mock private CircleMemberRepository circleMemberRepository;
    @Mock private UserRepository userRepository;
    @Mock private NudgeService nudgeService;
    @Mock private com.gullygram.backend.repository.StudentSkillHistoryRepository skillHistoryRepository;

    @InjectMocks private SkillService skillService;

    private UUID circleId;
    private UUID studentId;
    private User coach;
    private User student;
    private Circle circle;

    @BeforeEach
    void setUp() {
        circleId = UUID.randomUUID();
        studentId = UUID.randomUUID();
        coach = User.builder().id(UUID.randomUUID()).build();
        student = User.builder().id(studentId).build();
        circle = Circle.builder().id(circleId).name("Dolphins").build();
    }

    private UpdateSkillRequest skillReq() {
        UpdateSkillRequest r = new UpdateSkillRequest();
        r.setCurrentStage("FREE_25M");
        UpdateSkillRequest.SkillEntry e1 = new UpdateSkillRequest.SkillEntry();
        e1.setSkillName("Freestyle"); e1.setLevel(4); e1.setProgressPct(80);
        UpdateSkillRequest.SkillEntry e2 = new UpdateSkillRequest.SkillEntry();
        e2.setSkillName("Backstroke"); e2.setLevel(2); e2.setProgressPct(45);
        r.setSkills(List.of(e1, e2));
        return r;
    }

    @Test
    void updateSkills_asCoach_createsProfileWithBars() {
        when(circleRepository.findById(circleId)).thenReturn(Optional.of(circle));
        CircleMember coachMember = CircleMember.builder().role(CircleMember.CircleRole.OWNER).build();
        when(circleMemberRepository.findByCircleIdAndUserId(circleId, coach.getId()))
                .thenReturn(Optional.of(coachMember));
        when(userRepository.findById(studentId)).thenReturn(Optional.of(student));
        when(profileRepository.findByCircleIdAndUserId(circleId, studentId)).thenReturn(Optional.empty());
        when(profileRepository.save(any(StudentSkillProfile.class))).thenAnswer(i -> i.getArgument(0));

        SkillProfileResponse res = skillService.updateSkills(coach, circleId, studentId, skillReq());

        assertEquals("FREE_25M", res.getCurrentStage());
        assertEquals(2, res.getSkills().size());
        assertEquals(80, res.getSkills().get(0).getProgressPct());
    }

    @Test
    void updateSkills_asPlainMember_isForbidden() {
        when(circleRepository.findById(circleId)).thenReturn(Optional.of(circle));
        CircleMember member = CircleMember.builder().role(CircleMember.CircleRole.MEMBER).build();
        when(circleMemberRepository.findByCircleIdAndUserId(circleId, coach.getId()))
                .thenReturn(Optional.of(member));

        assertThrows(ResponseStatusException.class,
                () -> skillService.updateSkills(coach, circleId, studentId, skillReq()));
    }

    @Test
    void updateSkills_onExistingProfile_reconcilesInPlaceWithoutDuplicating() {
        when(circleRepository.findById(circleId)).thenReturn(Optional.of(circle));
        CircleMember coachMember = CircleMember.builder().role(CircleMember.CircleRole.OWNER).build();
        when(circleMemberRepository.findByCircleIdAndUserId(circleId, coach.getId()))
                .thenReturn(Optional.of(coachMember));
        when(userRepository.findById(studentId)).thenReturn(Optional.of(student));

        // Existing profile already has a "Freestyle" bar at 50%.
        com.gullygram.backend.entity.StudentSkillProfile existing =
                com.gullygram.backend.entity.StudentSkillProfile.builder()
                        .circle(circle).user(student).currentStage("FREE_10M").build();
        existing.getSkills().add(com.gullygram.backend.entity.StudentSkill.builder()
                .profile(existing).skillName("Freestyle").level(2).progressPct(50).build());
        when(profileRepository.findByCircleIdAndUserId(circleId, studentId)).thenReturn(Optional.of(existing));
        when(profileRepository.save(any(StudentSkillProfile.class))).thenAnswer(i -> i.getArgument(0));

        // Update the same "Freestyle" name (no clear/re-add → no duplicate row).
        UpdateSkillRequest r = new UpdateSkillRequest();
        r.setCurrentStage("FREE_25M");
        UpdateSkillRequest.SkillEntry e = new UpdateSkillRequest.SkillEntry();
        e.setSkillName("Freestyle"); e.setLevel(4); e.setProgressPct(80);
        r.setSkills(List.of(e));

        SkillProfileResponse res = skillService.updateSkills(coach, circleId, studentId, r);

        assertEquals("FREE_25M", res.getCurrentStage());
        assertEquals(1, res.getSkills().size(), "must update in place, not duplicate the bar");
        assertEquals(80, res.getSkills().get(0).getProgressPct());
        assertEquals(4, res.getSkills().get(0).getLevel());
    }

    @Test
    void updateSkills_progressClampedTo100() {
        when(circleRepository.findById(circleId)).thenReturn(Optional.of(circle));
        CircleMember coachMember = CircleMember.builder().role(CircleMember.CircleRole.ADMIN).build();
        when(circleMemberRepository.findByCircleIdAndUserId(circleId, coach.getId()))
                .thenReturn(Optional.of(coachMember));
        when(userRepository.findById(studentId)).thenReturn(Optional.of(student));
        when(profileRepository.findByCircleIdAndUserId(circleId, studentId)).thenReturn(Optional.empty());
        when(profileRepository.save(any(StudentSkillProfile.class))).thenAnswer(i -> i.getArgument(0));

        UpdateSkillRequest r = new UpdateSkillRequest();
        r.setCurrentStage("STROKES");
        UpdateSkillRequest.SkillEntry e = new UpdateSkillRequest.SkillEntry();
        e.setSkillName("Freestyle"); e.setLevel(5); e.setProgressPct(150); // over 100
        r.setSkills(List.of(e));

        SkillProfileResponse res = skillService.updateSkills(coach, circleId, studentId, r);
        assertEquals(100, res.getSkills().get(0).getProgressPct());
    }
}
