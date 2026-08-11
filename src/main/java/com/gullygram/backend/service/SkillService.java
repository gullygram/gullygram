package com.gullygram.backend.service;

import com.gullygram.backend.dto.request.UpdateSkillRequest;
import com.gullygram.backend.dto.response.SkillProfileResponse;
import com.gullygram.backend.entity.Circle;
import com.gullygram.backend.entity.CircleMember;
import com.gullygram.backend.entity.StudentSkill;
import com.gullygram.backend.entity.StudentSkillProfile;
import com.gullygram.backend.entity.User;
import com.gullygram.backend.repository.CircleMemberRepository;
import com.gullygram.backend.repository.CircleRepository;
import com.gullygram.backend.repository.StudentSkillProfileRepository;
import com.gullygram.backend.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;

/**
 * Records each student's swim-skill progression within a batch — the ladder
 * stage plus per-skill level bars. Only the batch OWNER or an ADMIN (an
 * assigned coach) may write; any member can read their own.
 */
@Service
@RequiredArgsConstructor
public class SkillService {

    private final StudentSkillProfileRepository profileRepository;
    private final CircleRepository circleRepository;
    private final CircleMemberRepository circleMemberRepository;
    private final UserRepository userRepository;
    private final NudgeService nudgeService;
    private final com.gullygram.backend.repository.StudentSkillHistoryRepository skillHistoryRepository;

    @Transactional
    public SkillProfileResponse updateSkills(User coach, UUID circleId, UUID studentId, UpdateSkillRequest req) {
        Circle circle = circleRepository.findById(circleId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Batch not found"));
        requireCoach(circleId, coach);

        User student = userRepository.findById(studentId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Student not found"));

        StudentSkillProfile profile = profileRepository
                .findByCircleIdAndUserId(circleId, studentId)
                .orElseGet(() -> StudentSkillProfile.builder()
                        .circle(circle).user(student).build());

        String previousStage = profile.getCurrentStage();
        profile.setCurrentStage(req.getCurrentStage());
        profile.setUpdatedBy(coach);

        // Reconcile in place: update existing bars, add new ones, drop removed ones.
        // A clear()+re-add would make Hibernate INSERT the new rows before deleting
        // the orphans, tripping the (profile_id, skill_name) unique key on update.
        Map<String, StudentSkill> existing = new HashMap<>();
        for (StudentSkill s : profile.getSkills()) existing.put(s.getSkillName(), s);

        Set<String> incoming = new HashSet<>();
        if (req.getSkills() != null) {
            for (UpdateSkillRequest.SkillEntry e : req.getSkills()) {
                if (e.getSkillName() == null || e.getSkillName().isBlank()) continue;
                String name = e.getSkillName().trim();
                incoming.add(name);
                int level = e.getLevel() != null ? e.getLevel() : 0;
                int pct = clamp(e.getProgressPct());
                StudentSkill cur = existing.get(name);
                if (cur != null) {
                    cur.setLevel(level);
                    cur.setProgressPct(pct);
                } else {
                    profile.getSkills().add(StudentSkill.builder()
                            .profile(profile).skillName(name).level(level).progressPct(pct).build());
                }
            }
        }
        profile.getSkills().removeIf(s -> !incoming.contains(s.getSkillName()));
        profile = profileRepository.save(profile);

        // Snapshot this update so reports keep a progress timeline (DEF-06).
        String snapshot = profile.getSkills().stream()
                .map(s -> s.getSkillName() + ":L" + (s.getLevel() != null ? s.getLevel() : 0) + ":" + (s.getProgressPct() != null ? s.getProgressPct() : 0) + "%")
                .collect(Collectors.joining(", "));
        skillHistoryRepository.save(com.gullygram.backend.entity.StudentSkillHistory.builder()
                .circleId(circleId).userId(studentId)
                .stage(req.getCurrentStage()).skillsJson(snapshot)
                .updatedBy(coach.getId()).build());

        // Notify the student's parent when they advance to a new stage.
        String newStage = req.getCurrentStage();
        if (newStage != null && !newStage.isBlank() && !newStage.equals(previousStage)) {
            String who = student.getProfile() != null ? student.getProfile().getRealName() : "Your child";
            nudgeService.notifyMemberOrGuardian(student,
                    com.gullygram.backend.entity.Notification.NotificationType.SKILL_LEVEL_UP,
                    "🏅 Leveled up!",
                    who + " reached " + newStage.replace('_', ' ') + " in " + circle.getName(),
                    "circle", circleId);
        }
        return toResponse(profile);
    }

    @Transactional(readOnly = true)
    public SkillProfileResponse getProfile(UUID circleId, UUID studentId) {
        return profileRepository.findByCircleIdAndUserId(circleId, studentId)
                .map(this::toResponse)
                .orElseGet(() -> {
                    User u = userRepository.findById(studentId).orElse(null);
                    var p = u != null ? u.getProfile() : null;
                    return SkillProfileResponse.builder()
                            .userId(studentId)
                            .alias(p != null ? p.getAlias() : null)
                            .realName(p != null ? p.getRealName() : null)
                            .currentStage(null)
                            .skills(List.of())
                            .build();
                });
    }

    @Transactional(readOnly = true)
    public List<SkillProfileResponse> getCircleProfiles(UUID circleId) {
        return profileRepository.findByCircleId(circleId).stream()
                .map(this::toResponse)
                .collect(Collectors.toList());
    }

    /** Progress timeline — every stage/skill snapshot for a student, newest first. */
    public List<SkillHistoryEntry> getHistory(UUID circleId, UUID studentId) {
        return skillHistoryRepository.findByCircleIdAndUserIdOrderByCreatedAtDesc(circleId, studentId).stream()
                .map(h -> new SkillHistoryEntry(h.getStage(), h.getSkillsJson(), h.getCreatedAt()))
                .collect(Collectors.toList());
    }

    public record SkillHistoryEntry(String stage, String skills, java.time.LocalDateTime at) {}

    // ── helpers ──

    private void requireCoach(UUID circleId, User caller) {
        CircleMember m = circleMemberRepository.findByCircleIdAndUserId(circleId, caller.getId())
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.FORBIDDEN, "Not a member of this batch"));
        if (m.getRole() != CircleMember.CircleRole.OWNER && m.getRole() != CircleMember.CircleRole.ADMIN) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Only the coach can update skills");
        }
    }

    private static int clamp(Integer pct) {
        if (pct == null) return 0;
        return Math.max(0, Math.min(100, pct));
    }

    private SkillProfileResponse toResponse(StudentSkillProfile p) {
        var profile = p.getUser().getProfile();
        return SkillProfileResponse.builder()
                .userId(p.getUser().getId())
                .alias(profile != null ? profile.getAlias() : null)
                .realName(profile != null ? profile.getRealName() : null)
                .currentStage(p.getCurrentStage())
                .skills(p.getSkills().stream()
                        .map(s -> SkillProfileResponse.SkillBar.builder()
                                .skillName(s.getSkillName())
                                .level(s.getLevel() != null ? s.getLevel() : 0)
                                .progressPct(s.getProgressPct() != null ? s.getProgressPct() : 0)
                                .build())
                        .collect(Collectors.toList()))
                .build();
    }
}
