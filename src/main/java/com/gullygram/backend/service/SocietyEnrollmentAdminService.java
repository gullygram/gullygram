package com.gullygram.backend.service;

import com.gullygram.backend.config.AgeBandProperties;
import com.gullygram.backend.dto.request.AddSocietyMemberPayload;
import com.gullygram.backend.dto.request.SocietyMemberSportPayload;
import com.gullygram.backend.dto.response.AddSocietyMemberResult;
import com.gullygram.backend.dto.response.EnrollmentRequestAdminResponse;
import com.gullygram.backend.dto.response.SocietyMemberResponse;
import com.gullygram.backend.entity.*;
import com.gullygram.backend.exception.BadRequestException;
import com.gullygram.backend.exception.DuplicateSocietyMemberException;
import com.gullygram.backend.exception.ResourceNotFoundException;
import com.gullygram.backend.repository.*;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;
import org.springframework.web.server.ResponseStatusException;

import java.time.LocalDateTime;
import java.util.*;

/**
 * Admin side of enrollment: decide demo/enroll requests, and manage the
 * resulting per-sport roster.
 *
 * <p>Two paths reach the roster — approving a request, and adding someone
 * directly — and both write the same {@link SocietyMember} row. People without
 * an app account get a credential-less one via {@link ManagedAccountService},
 * so attendance and skill tracking can attach to them later.
 */
@Service
@RequiredArgsConstructor
@lombok.extern.slf4j.Slf4j
public class SocietyEnrollmentAdminService {

    private final SocietyRepository societyRepository;
    private final SocietySportRepository societySportRepository;
    private final SocietyMemberRepository societyMemberRepository;
    private final EnrollmentRequestRepository enrollmentRequestRepository;
    private final FamilyMemberRepository familyMemberRepository;
    private final SocietyActivityRepository societyActivityRepository;
    private final GuardianInviteRepository guardianInviteRepository;
    private final UserRepository userRepository;
    private final ManagedAccountService managedAccountService;
    private final NotificationService notificationService;
    private final AgeBandProperties ageBands;

    // ── requests ──────────────────────────────────────────────────────────

    @Transactional(readOnly = true)
    public List<EnrollmentRequestAdminResponse> listRequests(UUID societyId, EnrollmentRequest.Status status) {
        Society society = findSociety(societyId);
        List<EnrollmentRequest> requests = status != null
            ? enrollmentRequestRepository.findBySocietyIdAndStatusOrderByCreatedAtDesc(societyId, status)
            : enrollmentRequestRepository.findBySocietyIdOrderByCreatedAtDesc(societyId);

        // Names of sports the society currently offers (for block-reason check).
        Set<String> offeredSports = society.getSports().stream()
            .map(s -> s.getName().trim().toLowerCase())
            .collect(java.util.stream.Collectors.toSet());

        // One lookup for every requester rather than one per row.
        Map<UUID, User> requesters = new HashMap<>();
        for (User u : userRepository.findAllById(
                requests.stream().map(EnrollmentRequest::getUserId).distinct().toList())) {
            requesters.put(u.getId(), u);
        }

        return requests.stream()
            .map(r -> {
                User requester = requesters.get(r.getUserId());
                String name = requester != null && requester.getProfile() != null
                    ? requester.getProfile().getRealName() : null;
                String phone = requester != null ? requester.getPhone() : null;
                String blockReason = null;
                if (r.getStatus() == EnrollmentRequest.Status.PENDING
                        && !offeredSports.contains(r.getSportName().trim().toLowerCase())) {
                    blockReason = "This society no longer offers " + r.getSportName() + " — fix its sports first";
                }
                return EnrollmentRequestAdminResponse.from(r, name, phone, ageBands::categoryFor, blockReason);
            })
            .toList();
    }

    /**
     * Approve a request: every member on it lands on the roster for the
     * requested sport — ENROLLED for an enroll request, TRIAL for a demo.
     *
     * <p>Idempotent. Re-running finds the rows already there and leaves them
     * alone, and the PENDING precondition stops two admin tabs both approving.
     */
    @Transactional
    public EnrollmentRequestAdminResponse approve(UUID societyId, UUID requestId, UUID adminId) {
        Society society = findSociety(societyId);
        EnrollmentRequest request = findRequest(societyId, requestId);
        requirePending(request);

        SocietySport sport = resolveSport(society, request.getSportName());
        User requester = userRepository.findById(request.getUserId())
            .orElseThrow(() -> new ResourceNotFoundException("Requester no longer exists"));

        SocietyMember.Status memberStatus = request.getType() == EnrollmentRequest.Type.ENROLL
            ? SocietyMember.Status.ENROLLED
            : SocietyMember.Status.TRIAL;

        List<String> names = new ArrayList<>();
        for (EnrollmentRequestMember snapshot : request.getMembers()) {
            User person = resolvePerson(snapshot, requester);
            upsertMember(sport, person, snapshot.getAge(), memberStatus,
                SocietyMember.Source.REQUEST, request.getId(), adminId);
            names.add(snapshot.getName());
        }

        request.setStatus(EnrollmentRequest.Status.ACCEPTED);
        request.setDecidedAt(LocalDateTime.now());
        request.setDecidedBy(adminId);
        enrollmentRequestRepository.save(request);

        String verb = request.getType() == EnrollmentRequest.Type.ENROLL
            ? "enrolled in" : "confirmed for a demo of";
        recordActivity(societyId, request.getUserId(),
            describe(names) + " " + (names.size() == 1 ? "was " : "were ") + verb + " " + sport.getName() + ".");
        notify(request.getUserId(), adminId, request.getId(),
            "Your " + typeWord(request) + " request for " + sport.getName() + " was approved.");

        return EnrollmentRequestAdminResponse.from(request,
            requester.getProfile() != null ? requester.getProfile().getRealName() : null,
            requester.getPhone(), ageBands::categoryFor);
    }

    /** Reject with a reason. Nothing is created — no roster rows, no accounts. */
    @Transactional
    public EnrollmentRequestAdminResponse reject(UUID societyId, UUID requestId, UUID adminId, String note) {
        findSociety(societyId);
        EnrollmentRequest request = findRequest(societyId, requestId);
        requirePending(request);
        if (!StringUtils.hasText(note)) {
            throw new BadRequestException("A reason is required so the requester knows why");
        }

        request.setStatus(EnrollmentRequest.Status.REJECTED);
        request.setDecisionNote(note.trim());
        request.setDecidedAt(LocalDateTime.now());
        request.setDecidedBy(adminId);
        enrollmentRequestRepository.save(request);

        notify(request.getUserId(), adminId, request.getId(),
            "Your " + typeWord(request) + " request for " + request.getSportName()
                + " was declined: " + note.trim());

        User requester = userRepository.findById(request.getUserId()).orElse(null);
        return EnrollmentRequestAdminResponse.from(request,
            requester != null && requester.getProfile() != null ? requester.getProfile().getRealName() : null,
            requester != null ? requester.getPhone() : null, ageBands::categoryFor);
    }

    // ── roster ────────────────────────────────────────────────────────────

    @Transactional(readOnly = true)
    public List<SocietyMemberResponse> listMembers(UUID societyId, UUID sportId,
                                                   SocietyMember.Status status, String search) {
        findSociety(societyId);
        String needle = StringUtils.hasText(search) ? search.trim().toLowerCase() : null;

        List<SocietyMember> members = societyMemberRepository.findBySociety(societyId).stream()
            .filter(m -> sportId == null || m.getSocietySport().getId().equals(sportId))
            .filter(m -> status == null || m.getStatus() == status)
            .filter(m -> needle == null || nameOf(m).toLowerCase().contains(needle))
            .toList();

        Map<UUID, String> codes = pendingCodesFor(members);
        return members.stream()
            .map(m -> SocietyMemberResponse.from(m, ageBands.categoryFor(m.getAge()),
                codes.get(m.getUser().getId())))
            .toList();
    }

    private String nameOf(SocietyMember member) {
        return member.getUser().getProfile() != null && member.getUser().getProfile().getRealName() != null
            ? member.getUser().getProfile().getRealName() : "";
    }

    /**
     * Add someone directly — the path for students who joined offline and never
     * used the app. Blocks on a name+age match within the society unless the
     * caller confirms with {@code force}.
     */
    @Transactional
    public AddSocietyMemberResult addMember(UUID societyId, AddSocietyMemberPayload payload, UUID adminId) {
        Society society = findSociety(societyId);
        SocietySport sport = requireSportOf(society, payload.getSocietySportId());
        String name = payload.getName().trim();

        if (!payload.isForce()) {
            List<DuplicateSocietyMemberException.Candidate> matches =
                findDuplicates(societyId, name, payload.getAge());
            if (!matches.isEmpty()) {
                throw new DuplicateSocietyMemberException(matches);
            }
        }

        // A parent already on the platform gets linked straight away; otherwise
        // we hand back a claim code for them to use later.
        User guardian = null;
        if (StringUtils.hasText(payload.getParentPhone())) {
            guardian = userRepository.findByPhone(payload.getParentPhone().trim()).orElse(null);
        }

        User person = managedAccountService.createManagedAccount(name, guardian);
        String code = null;
        if (guardian == null) {
            User admin = userRepository.findById(adminId)
                .orElseThrow(() -> new ResourceNotFoundException("Admin not found"));
            code = managedAccountService.createInvite(
                person, StringUtils.hasText(payload.getParentPhone())
                    ? payload.getParentPhone().trim() : null, admin).getCode();
        }

        SocietyMember.Status status = payload.getStatus() != null
            ? payload.getStatus() : SocietyMember.Status.ENROLLED;
        SocietyMember member = upsertMember(sport, person, payload.getAge(), status,
            SocietyMember.Source.ADMIN, null, adminId);

        recordActivity(societyId, null, name + " was added to " + sport.getName() + ".");

        return AddSocietyMemberResult.builder()
            .member(SocietyMemberResponse.from(member, ageBands.categoryFor(payload.getAge()), code))
            .guardianCode(code)
            .build();
    }

    /** Put someone already in this society onto another of its sports. */
    @Transactional
    public SocietyMemberResponse addExistingToSport(UUID societyId, UUID userId,
                                                    SocietyMemberSportPayload payload, UUID adminId) {
        Society society = findSociety(societyId);
        SocietySport sport = requireSportOf(society, payload.getSocietySportId());

        SocietyMember existing = societyMemberRepository.findBySociety(societyId).stream()
            .filter(m -> m.getStatus() != SocietyMember.Status.INACTIVE)
            .filter(m -> m.getUser().getId().equals(userId))
            .findFirst()
            .orElseThrow(() -> new ResourceNotFoundException("That person is not in this society"));

        SocietyMember.Status status = payload.getStatus() != null
            ? payload.getStatus() : SocietyMember.Status.ENROLLED;
        SocietyMember member = upsertMember(sport, existing.getUser(), existing.getAge(), status,
            SocietyMember.Source.ADMIN, null, adminId);
        return SocietyMemberResponse.from(member, ageBands.categoryFor(member.getAge()), null);
    }

    /** TRIAL → ENROLLED, or either → INACTIVE. Rows are never hard-deleted. */
    @Transactional
    public SocietyMemberResponse updateStatus(UUID societyId, UUID memberId, SocietyMember.Status status) {
        findSociety(societyId);
        SocietyMember member = societyMemberRepository.findById(memberId)
            .orElseThrow(() -> new ResourceNotFoundException("Member not found"));
        if (!member.getSocietySport().getSociety().getId().equals(societyId)) {
            throw new ResourceNotFoundException("Member not found");
        }
        member.setStatus(status);
        societyMemberRepository.save(member);
        return SocietyMemberResponse.from(member, ageBands.categoryFor(member.getAge()), null);
    }

    public long countPendingRequests(UUID societyId) {
        return enrollmentRequestRepository.countBySocietyIdAndStatus(
            societyId, EnrollmentRequest.Status.PENDING);
    }

    // ── helpers ───────────────────────────────────────────────────────────

    /**
     * Resolve a request snapshot to an account. Reuses the family member's
     * existing managed account when there is one, so a child enrolled in a
     * second sport months later stays one person rather than becoming two with
     * split history.
     */
    private User resolvePerson(EnrollmentRequestMember snapshot, User requester) {
        FamilyMember family = snapshot.getFamilyMemberId() != null
            ? familyMemberRepository.findById(snapshot.getFamilyMemberId()).orElse(null)
            : null;

        if (family != null && family.getManagedUserId() != null) {
            User existing = userRepository.findById(family.getManagedUserId()).orElse(null);
            if (existing != null) return existing;
        }

        // The requester made the request, so guardianship is already known —
        // no claim code needed on this path.
        User person = managedAccountService.createManagedAccount(snapshot.getName(), requester);
        if (family != null) {
            family.setManagedUserId(person.getId());
            familyMemberRepository.save(family);
        }
        return person;
    }

    /**
     * Create the roster row, or reconcile an existing one. A TRIAL upgrades to
     * ENROLLED; an existing ENROLLED is left alone so approving twice is safe.
     */
    private SocietyMember upsertMember(SocietySport sport, User person, Integer age,
                                       SocietyMember.Status status, SocietyMember.Source source,
                                       UUID requestId, UUID adminId) {
        SocietyMember member = societyMemberRepository
            .findBySocietySportIdAndUserId(sport.getId(), person.getId())
            .orElse(null);

        if (member == null) {
            member = SocietyMember.builder()
                .societySport(sport)
                .user(person)
                .age(age)
                .status(status)
                .source(source)
                .enrollmentRequestId(requestId)
                .addedBy(adminId)
                .build();
        } else {
            boolean upgrade = member.getStatus() != SocietyMember.Status.ENROLLED
                && status == SocietyMember.Status.ENROLLED;
            boolean reactivate = member.getStatus() == SocietyMember.Status.INACTIVE;
            if (upgrade || reactivate) {
                member.setStatus(status);
            }
            if (requestId != null) {
                member.setEnrollmentRequestId(requestId);
            }
        }
        return societyMemberRepository.save(member);
    }

    private List<DuplicateSocietyMemberException.Candidate> findDuplicates(
            UUID societyId, String name, Integer age) {
        List<DuplicateSocietyMemberException.Candidate> matches = new ArrayList<>();
        for (SocietyMember m : societyMemberRepository.findBySociety(societyId)) {
            if (m.getStatus() == SocietyMember.Status.INACTIVE) continue;
            String existing = m.getUser().getProfile() != null
                ? m.getUser().getProfile().getRealName() : null;
            if (existing == null || !existing.trim().equalsIgnoreCase(name)) continue;
            if (!Objects.equals(m.getAge(), age)) continue;
            matches.add(DuplicateSocietyMemberException.Candidate.builder()
                .userId(m.getUser().getId())
                .name(existing)
                .age(m.getAge())
                .sportName(m.getSocietySport().getName())
                .status(m.getStatus().name())
                .build());
        }
        return matches;
    }

    /** Outstanding claim codes keyed by person, so the roster can re-show them. */
    private Map<UUID, String> pendingCodesFor(List<SocietyMember> members) {
        List<UUID> unlinked = members.stream()
            .map(SocietyMember::getUser)
            .filter(u -> u.getManagedBy() == null && u.isManagedKid())
            .map(User::getId)
            .distinct()
            .toList();
        if (unlinked.isEmpty()) return Map.of();

        Map<UUID, String> codes = new HashMap<>();
        for (GuardianInvite invite : guardianInviteRepository
                .findByChildUserIdInAndStatus(unlinked, GuardianInvite.Status.PENDING)) {
            codes.putIfAbsent(invite.getChildUser().getId(), invite.getCode());
        }
        return codes;
    }

    /**
     * Match the request's free-text sport name to a sport the society actually
     * offers. Requests store the name as text, so this is where a stale or
     * renamed sport is caught rather than producing an orphan roster row.
     */
    private SocietySport resolveSport(Society society, String sportName) {
        return society.getSports().stream()
            .filter(s -> s.getName().trim().equalsIgnoreCase(sportName.trim()))
            .findFirst()
            .orElseThrow(() -> new ResponseStatusException(HttpStatus.UNPROCESSABLE_ENTITY,
                "This society no longer offers " + sportName + " — fix its sports first"));
    }

    private SocietySport requireSportOf(Society society, UUID sportId) {
        SocietySport sport = societySportRepository.findById(sportId)
            .orElseThrow(() -> new ResourceNotFoundException("Sport not found"));
        if (sport.getSociety() == null || !sport.getSociety().getId().equals(society.getId())) {
            throw new ResourceNotFoundException("Sport not found");
        }
        return sport;
    }

    private void requirePending(EnrollmentRequest request) {
        if (request.getStatus() != EnrollmentRequest.Status.PENDING) {
            throw new ResponseStatusException(HttpStatus.CONFLICT,
                "This request was already " + request.getStatus().name().toLowerCase());
        }
    }

    private EnrollmentRequest findRequest(UUID societyId, UUID requestId) {
        EnrollmentRequest request = enrollmentRequestRepository.findById(requestId)
            .orElseThrow(() -> new ResourceNotFoundException("Request not found"));
        if (!request.getSocietyId().equals(societyId)) {
            throw new ResourceNotFoundException("Request not found");
        }
        return request;
    }

    private Society findSociety(UUID societyId) {
        return societyRepository.findByIdAndDeletedFalse(societyId)
            .orElseThrow(() -> new ResourceNotFoundException("Society not found"));
    }

    private void recordActivity(UUID societyId, UUID userId, String message) {
        societyActivityRepository.save(SocietyActivity.builder()
            .societyId(societyId)
            .userId(userId)
            .message(message)
            .build());
    }

    /**
     * Telling the requester is a side effect, not the point — a notification
     * failure must not roll back the decision itself. Same containment
     * NudgeService uses.
     */
    private void notify(UUID userId, UUID adminId, UUID requestId, String message) {
        try {
            notificationService.createInApp(userId, Notification.NotificationType.MEMBERSHIP,
                adminId, "ENROLLMENT_REQUEST", requestId, message);
        } catch (Exception e) {
            log.warn("Could not notify {} about request {}: {}", userId, requestId, e.getMessage());
        }
    }

    private String typeWord(EnrollmentRequest request) {
        return request.getType() == EnrollmentRequest.Type.ENROLL ? "enrollment" : "demo";
    }

    private String describe(List<String> names) {
        return names.size() == 1 ? names.get(0) : names.size() + " members";
    }
}
