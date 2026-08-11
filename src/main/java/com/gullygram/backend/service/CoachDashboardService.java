package com.gullygram.backend.service;

import com.gullygram.backend.entity.CoachProfile;
import com.gullygram.backend.entity.Society;
import com.gullygram.backend.entity.SocietyMember;
import com.gullygram.backend.entity.SocietySport;
import com.gullygram.backend.exception.ResourceNotFoundException;
import com.gullygram.backend.repository.CoachProfileRepository;
import com.gullygram.backend.repository.SocietyMemberRepository;
import com.gullygram.backend.repository.SocietySportRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.time.LocalDate;
import java.util.*;

/**
 * What a coach sees and may touch: the societies they are assigned to and, within
 * each, only the sports they are tagged to.
 *
 * <p>Tagged sports rather than every sport in the society is the authorisation
 * boundary — a swimming coach has no business marking the cricket register — and
 * {@link #requireTaggedSport} enforces it on every write rather than trusting the
 * UI to hide what it shouldn't offer.
 */
@Service
@RequiredArgsConstructor
public class CoachDashboardService {

    private final CoachProfileRepository coachProfileRepository;
    private final SocietySportRepository societySportRepository;
    private final SocietyMemberRepository societyMemberRepository;
    private final com.gullygram.backend.repository.SocietyAttendanceRepository attendanceRepository;

    @Transactional(readOnly = true)
    public Overview overview(UUID coachUserId) {
        CoachProfile coach = profileOrThrow(coachUserId);
        LocalDate today = LocalDate.now();

        int students = 0;
        int markedToday = 0;
        for (SocietySport sport : coach.getTaggedSports()) {
            students += activeMembers(sport).size();
            markedToday += attendanceRepository.findLiveForSportOnDate(sport.getId(), today).size();
        }
        return new Overview(students, coach.getTaggedSports().size(),
            coach.getSocieties().size(), markedToday);
    }

    /** Societies the coach is assigned to, each with the sports they coach there. */
    @Transactional(readOnly = true)
    public List<SocietyGroup> mySocieties(UUID coachUserId) {
        CoachProfile coach = profileOrThrow(coachUserId);

        // Group tagged sports by their society, so a coach tagged to two sports
        // in one society sees one card rather than two.
        Map<UUID, List<SocietySport>> sportsBySociety = new LinkedHashMap<>();
        for (SocietySport sport : coach.getTaggedSports()) {
            if (sport.getSociety() == null || Boolean.TRUE.equals(sport.getSociety().getDeleted())) continue;
            sportsBySociety.computeIfAbsent(sport.getSociety().getId(), k -> new ArrayList<>()).add(sport);
        }

        List<SocietyGroup> groups = new ArrayList<>();
        for (Society society : coach.getSocieties()) {
            if (Boolean.TRUE.equals(society.getDeleted())) continue;
            List<SocietySport> sports = sportsBySociety.getOrDefault(society.getId(), List.of());
            List<SportSummary> summaries = sports.stream()
                .sorted(Comparator.comparing(SocietySport::getName))
                .map(s -> new SportSummary(s.getId(), s.getName(), s.getLogoUrl(),
                    activeMembers(s).size(), !s.getStages().isEmpty()))
                .toList();
            groups.add(new SocietyGroup(society.getId(), society.getName(),
                society.getFullAddress(), summaries));
        }
        groups.sort(Comparator.comparing(SocietyGroup::societyName));
        return groups;
    }

    /**
     * Assert the caller coaches this sport, returning it. Throws 403 rather than
     * 404 when the sport exists but isn't theirs, so a mis-assigned coach gets a
     * message they can act on.
     */
    @Transactional(readOnly = true)
    public SocietySport requireTaggedSport(UUID coachUserId, UUID societySportId) {
        CoachProfile coach = profileOrThrow(coachUserId);
        SocietySport sport = societySportRepository.findById(societySportId)
            .orElseThrow(() -> new ResourceNotFoundException("Sport not found"));
        boolean tagged = coach.getTaggedSports().stream()
            .anyMatch(s -> s.getId().equals(societySportId));
        if (!tagged) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN,
                "You don't coach " + sport.getName() + " at this society");
        }
        return sport;
    }

    private List<SocietyMember> activeMembers(SocietySport sport) {
        if (sport.getSociety() == null) return List.of();
        return societyMemberRepository.findBySociety(sport.getSociety().getId()).stream()
            .filter(m -> m.getSocietySport().getId().equals(sport.getId()))
            .filter(m -> m.getStatus() != SocietyMember.Status.INACTIVE)
            .toList();
    }

    private CoachProfile profileOrThrow(UUID coachUserId) {
        return coachProfileRepository.findByUserId(coachUserId)
            .orElseThrow(() -> new ResponseStatusException(HttpStatus.FORBIDDEN,
                "No coach profile for this account — ask an admin to set one up"));
    }

    public record Overview(int studentsCount, int sportsCount, int societiesCount, int markedToday) {}

    public record SportSummary(UUID societySportId, String name, String logoUrl,
                               int activeMembers, boolean hasLadder) {}

    public record SocietyGroup(UUID societyId, String societyName, String address,
                               List<SportSummary> sports) {}
}
