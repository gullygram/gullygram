package com.gullygram.backend.service;

import com.gullygram.backend.config.AgeBandProperties;
import com.gullygram.backend.dto.request.EnrollmentRequestPayload;
import com.gullygram.backend.dto.response.*;
import com.gullygram.backend.entity.*;
import com.gullygram.backend.exception.BadRequestException;
import com.gullygram.backend.exception.ResourceNotFoundException;
import com.gullygram.backend.repository.*;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.*;

/**
 * USER-facing society flow: browse societies, their coaches and supported
 * sports (with the caller's per-sport state), the activity log, and creating
 * demo/enroll requests.
 */
@Service
@RequiredArgsConstructor
public class SocietyUserService {

    private final SocietyRepository societyRepository;
    private final CoachSocietyRepository coachSocietyRepository;
    private final FamilyMemberRepository familyMemberRepository;
    private final EnrollmentRequestRepository enrollmentRequestRepository;
    private final SocietyMemberRepository societyMemberRepository;
    private final SocietyActivityRepository societyActivityRepository;
    private final AgeBandProperties ageBands;

    @Transactional(readOnly = true)
    public List<SocietyResponse> listSocieties() {
        return societyRepository.findByDeletedFalseOrderByNameAsc().stream()
            .map(SocietyResponse::from)
            .toList();
    }

    @Transactional(readOnly = true)
    public SocietyResponse getSociety(UUID societyId) {
        return SocietyResponse.from(findSociety(societyId));
    }

    @Transactional(readOnly = true)
    public List<SocietyCoachResponse> getCoaches(UUID societyId) {
        findSociety(societyId); // 404 if missing/deleted
        return coachSocietyRepository.findCoachesBySocietyId(societyId).stream()
            .map(c -> SocietyCoachResponse.from(c, societyId))
            .toList();
    }

    /**
     * Sports offered by a society (society-owned: name + logo + class count),
     * each with its coach count (coaches tagged to it) and the caller's state.
     */
    @Transactional(readOnly = true)
    public List<SocietySportResponse> getSports(UUID societyId, UUID userId) {
        Society society = findSociety(societyId);

        // Count coaches tagged to each society sport.
        Map<UUID, Integer> coachCountBySportId = new HashMap<>();
        for (CoachProfile coach : coachSocietyRepository.findCoachesBySocietyId(societyId)) {
            for (SocietySport tagged : coach.getTaggedSports()) {
                if (tagged.getSociety() != null && societyId.equals(tagged.getSociety().getId())) {
                    coachCountBySportId.merge(tagged.getId(), 1, Integer::sum);
                }
            }
        }

        List<EnrollmentRequest> myRequests =
            enrollmentRequestRepository.findByUserIdAndSocietyId(userId, societyId);
        List<SocietyMember> myMemberships =
            societyMemberRepository.findForUserAndManaged(societyId, userId);

        return society.getSports().stream()
            .map(sport -> {
                SportState state = userState(myRequests, myMemberships, sport.getName());
                return SocietySportResponse.builder()
                    .id(sport.getId())
                    .sportName(sport.getName())
                    .logoUrl(sport.getLogoUrl())
                    .coachCount(coachCountBySportId.getOrDefault(sport.getId(), 0))
                    .classCount(sport.getClassCount() != null ? sport.getClassCount() : 0)
                    .userState(state.state())
                    .decisionNote(state.note())
                    .build();
            })
            .sorted(Comparator.comparing(SocietySportResponse::getSportName))
            .toList();
    }

    /** A per-sport state plus the reject reason when there is one. */
    private record SportState(String state, String note) {
        static SportState of(String state) {
            return new SportState(state, null);
        }
    }

    /**
     * The caller's state for one sport, in priority order: an actual roster
     * place wins, then a request awaiting a decision, then the last rejection.
     *
     * <p>Roster rows belong to the people being enrolled — usually children who
     * have no login — so {@code memberships} spans the caller plus everyone they
     * manage, not just the caller.
     */
    private SportState userState(List<EnrollmentRequest> requests,
                                 List<SocietyMember> memberships,
                                 String sportName) {
        boolean enrolled = memberships.stream().anyMatch(m ->
            m.getSocietySport().getName().equalsIgnoreCase(sportName)
                && m.getStatus() == SocietyMember.Status.ENROLLED);
        if (enrolled) return SportState.of("ENROLLED");

        boolean trial = memberships.stream().anyMatch(m ->
            m.getSocietySport().getName().equalsIgnoreCase(sportName)
                && m.getStatus() == SocietyMember.Status.TRIAL);
        if (trial) return SportState.of("TRIAL");

        boolean enrollPending = requests.stream().anyMatch(r ->
            r.getSportName().equals(sportName)
                && r.getType() == EnrollmentRequest.Type.ENROLL
                && r.getStatus() == EnrollmentRequest.Status.PENDING);
        if (enrollPending) return SportState.of("ENROLL_REQUESTED");

        boolean demoPending = requests.stream().anyMatch(r ->
            r.getSportName().equals(sportName)
                && r.getType() == EnrollmentRequest.Type.DEMO
                && r.getStatus() == EnrollmentRequest.Status.PENDING);
        if (demoPending) return SportState.of("DEMO_REQUESTED");

        // Surface the most recent rejection so the parent knows why, and can
        // act on it — both buttons stay live in this state.
        return requests.stream()
            .filter(r -> r.getSportName().equals(sportName)
                && r.getStatus() == EnrollmentRequest.Status.REJECTED
                && r.getDecidedAt() != null)
            .max(Comparator.comparing(EnrollmentRequest::getDecidedAt))
            .map(r -> new SportState("REJECTED", r.getDecisionNote()))
            .orElseGet(() -> SportState.of("NONE"));
    }

    @Transactional(readOnly = true)
    public Page<SocietyActivityResponse> getActivity(UUID societyId, int page, int size) {
        findSociety(societyId);
        return societyActivityRepository
            .findBySocietyIdOrderByCreatedAtDesc(societyId, PageRequest.of(page, size))
            .map(SocietyActivityResponse::from);
    }

    /** User's personal activities in a society (Recent Activity card). */
    @Transactional(readOnly = true)
    public Page<SocietyActivityResponse> getMyActivity(UUID userId, UUID societyId, int page, int size) {
        findSociety(societyId);
        return societyActivityRepository
            .findBySocietyIdAndUserIdOrderByCreatedAtDesc(societyId, userId, PageRequest.of(page, size))
            .map(SocietyActivityResponse::from);
    }

    @Transactional
    public SocietySportResponse createRequest(UUID userId, UUID societyId, EnrollmentRequestPayload payload) {
        Society society = findSociety(societyId);
        String sportName = payload.getSportName().trim();

        // Sport must be one the society offers.
        boolean supported = society.getSports().stream()
            .anyMatch(s -> s.getName().equals(sportName));
        if (!supported) {
            throw new BadRequestException("This sport is not offered in this society");
        }

        // Duplicate guards. Deliberately keyed on a PENDING request or a live
        // roster place — not "any enroll request ever" — otherwise a rejected
        // request would lock the user out of this sport permanently.
        // Resolve + validate members (must belong to the caller) before the
        // duplicate guards, which are per-member: a parent whose first child is
        // already enrolled must still be able to enrol a second one.
        List<FamilyMember> selected = new ArrayList<>();
        for (UUID memberId : payload.getMemberIds()) {
            FamilyMember m = familyMemberRepository.findById(memberId)
                .orElseThrow(() -> new BadRequestException("Member not found"));
            if (!m.getUserId().equals(userId)) {
                throw new BadRequestException("A selected member does not belong to you");
            }
            selected.add(m);
        }

        if (payload.getType() == EnrollmentRequest.Type.ENROLL) {
            Set<UUID> enrolledHere = societyMemberRepository
                .findForUserAndManaged(societyId, userId).stream()
                .filter(m -> m.getSocietySport().getName().equalsIgnoreCase(sportName)
                    && m.getStatus() == SocietyMember.Status.ENROLLED)
                .map(m -> m.getUser().getId())
                .collect(java.util.stream.Collectors.toSet());

            // Only a fully redundant request is refused. A family member with no
            // managed account yet has never been enrolled anywhere.
            boolean everyoneAlreadyEnrolled = selected.stream().allMatch(m ->
                m.getManagedUserId() != null && enrolledHere.contains(m.getManagedUserId()));
            if (everyoneAlreadyEnrolled) {
                throw new BadRequestException(selected.size() == 1
                    ? selected.get(0).getName() + " is already enrolled in this sport"
                    : "Those members are already enrolled in this sport");
            }
            if (enrollmentRequestRepository.existsByUserIdAndSocietyIdAndSportNameAndTypeAndStatus(
                    userId, societyId, sportName,
                    EnrollmentRequest.Type.ENROLL, EnrollmentRequest.Status.PENDING)) {
                throw new BadRequestException("Your enrollment request for this sport is still being reviewed");
            }
        }
        if (payload.getType() == EnrollmentRequest.Type.DEMO
                && enrollmentRequestRepository.existsByUserIdAndSocietyIdAndSportNameAndTypeAndStatus(
                    userId, societyId, sportName, EnrollmentRequest.Type.DEMO, EnrollmentRequest.Status.PENDING)) {
            throw new BadRequestException("You've already requested a demo for this sport");
        }

        EnrollmentRequest request = EnrollmentRequest.builder()
            .userId(userId)
            .societyId(societyId)
            .sportName(sportName)
            .type(payload.getType())
            .status(EnrollmentRequest.Status.PENDING)
            .build();

        List<String> memberNames = new ArrayList<>();
        for (FamilyMember m : selected) {
            request.getMembers().add(EnrollmentRequestMember.builder()
                .request(request)
                .name(m.getName())
                .age(m.getAge())
                .category(ageBands.categoryFor(m.getAge()))
                // Provenance only — approval uses this to reuse the family
                // member's existing account instead of minting a second one.
                .familyMemberId(m.getId())
                .build());
            memberNames.add(m.getName());
        }

        enrollmentRequestRepository.save(request);

        // Activity log.
        String verb = payload.getType() == EnrollmentRequest.Type.ENROLL ? "enrolled" : "requested a demo for";
        String who = memberNames.size() == 1 ? memberNames.get(0) : memberNames.size() + " members";
        societyActivityRepository.save(SocietyActivity.builder()
            .societyId(societyId)
            .userId(userId)
            .message("You " + verb + " " + sportName + " for " + who + ".")
            .build());

        // Return the updated per-sport state so the UI can refresh buttons.
        SocietySport sport = society.getSports().stream()
            .filter(s -> s.getName().equals(sportName)).findFirst().orElse(null);
        int coachCount = (int) coachSocietyRepository.findCoachesBySocietyId(societyId).stream()
            .filter(c -> c.getTaggedSports().stream().anyMatch(s -> s.getName().equals(sportName)
                && s.getSociety() != null && societyId.equals(s.getSociety().getId())))
            .count();
        SportState state = userState(
            enrollmentRequestRepository.findByUserIdAndSocietyId(userId, societyId),
            societyMemberRepository.findForUserAndManaged(societyId, userId),
            sportName);
        return SocietySportResponse.builder()
            .id(sport != null ? sport.getId() : null)
            .sportName(sportName)
            .logoUrl(sport != null ? sport.getLogoUrl() : null)
            .coachCount(coachCount)
            .classCount(sport != null && sport.getClassCount() != null ? sport.getClassCount() : 0)
            .userState(state.state())
            .decisionNote(state.note())
            .build();
    }

    /**
     * The caller's "active players" in this society = distinct people of theirs
     * actually on a roster, across all sports.
     *
     * <p>Counted from the roster rather than from requests: a request that is
     * pending or was declined is not a player.
     */
    @Transactional(readOnly = true)
    public int activePlayers(UUID userId, UUID societyId) {
        findSociety(societyId);
        Set<UUID> players = new HashSet<>();
        for (SocietyMember m : societyMemberRepository.findForUserAndManaged(societyId, userId)) {
            if (m.getStatus() == SocietyMember.Status.ENROLLED) {
                players.add(m.getUser().getId());
            }
        }
        return players.size();
    }

    /** Active players list with names, ages, categories, and sport assignments. */
    @Transactional(readOnly = true)
    public List<ActivePlayerResponse> activePlayersDetail(UUID userId, UUID societyId) {
        findSociety(societyId);
        Map<UUID, List<String>> sportsPerMemberId = new HashMap<>();

        // Collect sport assignments for each family member on roster.
        for (SocietyMember m : societyMemberRepository.findForUserAndManaged(societyId, userId)) {
            if (m.getStatus() == SocietyMember.Status.ENROLLED) {
                sportsPerMemberId.computeIfAbsent(m.getUser().getId(), k -> new ArrayList<>())
                    .add(m.getSocietySport().getName());
            }
        }

        List<ActivePlayerResponse> result = new ArrayList<>();
        for (Map.Entry<UUID, List<String>> entry : sportsPerMemberId.entrySet()) {
            UUID managedUserId = entry.getKey();
            FamilyMember member = familyMemberRepository.findByManagedUserIdAndUserId(managedUserId, userId)
                .orElse(null);
            if (member != null) {
                String category = ageBands.categoryFor(member.getAge());
                FamilyMemberResponse memberResp = FamilyMemberResponse.from(member, category);
                result.add(ActivePlayerResponse.from(memberResp, entry.getValue()));
            }
        }

        return result.stream()
            .sorted(Comparator.comparing(ActivePlayerResponse::getName))
            .toList();
    }

    private Society findSociety(UUID societyId) {
        return societyRepository.findByIdAndDeletedFalse(societyId)
            .orElseThrow(() -> new ResourceNotFoundException("Society not found"));
    }
}
