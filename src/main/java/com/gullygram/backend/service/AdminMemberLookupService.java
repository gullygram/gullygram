package com.gullygram.backend.service;

import com.gullygram.backend.entity.SocietyMember;
import com.gullygram.backend.entity.User;
import com.gullygram.backend.exception.ResourceNotFoundException;
import com.gullygram.backend.repository.SocietyMemberProgressRepository;
import com.gullygram.backend.repository.SocietyMemberRepository;
import com.gullygram.backend.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/**
 * Everything admin needs about one person, across every society sport they're on:
 * balances, attendance, level, and history.
 *
 * <p>This is the "a parent rang about Rahul's balance" path — a user lookup rather
 * than a roster task, which is why it hangs off Manage Users instead of the
 * society screen.
 */
@Service
@RequiredArgsConstructor
public class AdminMemberLookupService {

    private final UserRepository userRepository;
    private final SocietyMemberRepository societyMemberRepository;
    private final SocietyMemberProgressRepository progressRepository;
    private final SocietyAttendanceService attendance;
    private final SocietyProgressService progressService;

    @Transactional(readOnly = true)
    public PersonView forUser(UUID userId) {
        User user = userRepository.findById(userId)
            .orElseThrow(() -> new ResourceNotFoundException("User not found"));

        LocalDate today = LocalDate.now();
        List<Enrolment> enrolments = new ArrayList<>();

        for (SocietyMember m : societyMemberRepository.findByUserId(userId)) {
            var sport = m.getSocietySport();
            var society = sport.getSociety();
            String stage = progressRepository.findBySocietyMemberId(m.getId())
                .map(p -> p.getCurrentStage()).orElse(null);
            var badges = attendance.progressFor(sport.getId(), userId, today);

            enrolments.add(new Enrolment(
                m.getId(),
                society != null ? society.getId() : null,
                society != null ? society.getName() : null,
                sport.getId(),
                sport.getName(),
                m.getStatus().name(),
                attendance.balanceOf(m),
                badges.sessionsAttended(),
                badges.streakWeeks(),
                stage,
                progressService.reachedAt(m.getId(), stage),
                attendance.history(sport.getId(), userId),
                attendance.grantHistory(m.getId())
            ));
        }

        User guardian = user.getManagedBy();
        return new PersonView(
            user.getId(),
            user.getProfile() != null ? user.getProfile().getRealName() : null,
            user.getProfile() != null ? user.getProfile().getAlias() : null,
            user.getEmail(),
            user.getPhone(),
            user.isManagedKid(),
            guardian != null ? guardian.getId() : null,
            guardian != null && guardian.getProfile() != null
                ? guardian.getProfile().getRealName() : null,
            guardian != null ? guardian.getPhone() : null,
            enrolments
        );
    }

    public record Enrolment(UUID memberId, UUID societyId, String societyName,
                            UUID societySportId, String sportName, String status,
                            int sessionsRemaining, int sessionsAttended, int streakWeeks,
                            String currentStage, java.time.LocalDateTime stageReachedAt,
                            List<SocietyAttendanceService.AttendanceRow> attendance,
                            List<SocietyAttendanceService.GrantRow> grants) {}

    public record PersonView(UUID userId, String realName, String alias, String email, String phone,
                             boolean managedAccount, UUID guardianId, String guardianName,
                             String guardianPhone, List<Enrolment> enrolments) {}
}
