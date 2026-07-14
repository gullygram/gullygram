package com.gullygram.backend.service;

import com.gullygram.backend.dto.request.AddCoachRequest;
import com.gullygram.backend.dto.request.CreateAcademyRequest;
import com.gullygram.backend.dto.request.CreateCircleRequest;
import com.gullygram.backend.dto.request.CreateProgramRequest;
import com.gullygram.backend.dto.response.AcademyKpiResponse;
import com.gullygram.backend.dto.response.AcademyResponse;
import com.gullygram.backend.dto.response.CircleResponse;
import com.gullygram.backend.entity.Academy;
import com.gullygram.backend.entity.AcademyStaff;
import com.gullygram.backend.entity.Circle;
import com.gullygram.backend.entity.CircleMember;
import com.gullygram.backend.entity.Program;
import com.gullygram.backend.entity.StudentSkillProfile;
import com.gullygram.backend.entity.User;
import com.gullygram.backend.repository.AcademyRepository;
import com.gullygram.backend.repository.AcademyStaffRepository;
import com.gullygram.backend.repository.CircleMemberRepository;
import com.gullygram.backend.repository.CircleRepository;
import com.gullygram.backend.repository.PaymentRepository;
import com.gullygram.backend.repository.ProgramRepository;
import com.gullygram.backend.repository.StudentSkillProfileRepository;
import com.gullygram.backend.repository.UserRepository;
import com.gullygram.backend.entity.Payment;
import com.gullygram.backend.util.GeoUtil;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.time.YearMonth;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.stream.Collectors;

/**
 * The academy umbrella: registration, coach roster, programs, batch creation
 * (delegated to {@link CircleService}), and the owner roll-up (KPIs + every
 * coach's students with fee / streak / skill state).
 */
@Service
@RequiredArgsConstructor
public class AcademyService {

    private final AcademyRepository academyRepository;
    private final AcademyStaffRepository staffRepository;
    private final ProgramRepository programRepository;
    private final CircleRepository circleRepository;
    private final CircleMemberRepository circleMemberRepository;
    private final PaymentRepository paymentRepository;
    private final StudentSkillProfileRepository skillProfileRepository;
    private final UserRepository userRepository;
    private final CircleService circleService;
    private final AuditService auditService;

    // ── Registration ──────────────────────────────────────────────────────

    @Transactional
    public AcademyResponse createAcademy(User owner, CreateAcademyRequest req) {
        if (academyRepository.existsByName(req.getName())) {
            throw new ResponseStatusException(HttpStatus.CONFLICT,
                    "An academy named " + req.getName() + " already exists");
        }

        Academy academy = Academy.builder()
                .name(req.getName().trim())
                .slug(slugify(req.getName()))
                .description(req.getDescription())
                .category(req.getCategory())
                .bannerUrl(req.getBannerUrl())
                .lat(req.getLat())
                .lon(req.getLon())
                .geohash(req.getLat() != null && req.getLon() != null
                        ? GeoUtil.generateGeohash(req.getLat(), req.getLon()) : null)
                .owner(owner)
                .bankAccountHolder(req.getBankAccountHolder())
                .bankAccountNumber(req.getBankAccountNumber())
                .bankIfsc(req.getBankIfsc())
                .defaultWhatsappNumber(req.getDefaultWhatsappNumber())
                .build();
        academy = academyRepository.save(academy);

        staffRepository.save(AcademyStaff.builder()
                .academy(academy)
                .user(owner)
                .role(AcademyStaff.StaffRole.OWNER)
                .build());

        // Promote the account to a business/company account.
        if (owner.getAccountType() != User.AccountType.COMPANY) {
            owner.setAccountType(User.AccountType.COMPANY);
            userRepository.save(owner);
        }

        return toResponse(academy, AcademyStaff.StaffRole.OWNER);
    }

    @Transactional(readOnly = true)
    public List<AcademyResponse> getMyAcademies(User user) {
        return staffRepository.findByUserId(user.getId()).stream()
                .map(s -> toResponse(s.getAcademy(), s.getRole()))
                .collect(Collectors.toList());
    }

    @Transactional(readOnly = true)
    public AcademyResponse getAcademy(UUID academyId, User user) {
        Academy academy = loadAcademy(academyId);
        AcademyStaff.StaffRole role = staffRepository
                .findByAcademyIdAndUserId(academyId, user.getId())
                .map(AcademyStaff::getRole).orElse(null);
        return toResponse(academy, role);
    }

    /** Owner-only: save payout details once so every future paid batch inherits them automatically. */
    @Transactional
    public AcademyResponse updateBankDetails(User caller, UUID academyId, com.gullygram.backend.dto.request.UpdateBankDetailsRequest req) {
        Academy academy = loadAcademy(academyId);
        AcademyStaff.StaffRole role = staffRepository
                .findByAcademyIdAndUserId(academyId, caller.getId())
                .map(AcademyStaff::getRole).orElse(null);
        if (role != AcademyStaff.StaffRole.OWNER) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Only the owner can set payout details");
        }
        if (req.getBankAccountHolder() != null && !req.getBankAccountHolder().isBlank()) {
            academy.setBankAccountHolder(req.getBankAccountHolder().trim());
        }
        if (req.getBankAccountNumber() != null && !req.getBankAccountNumber().isBlank()) {
            academy.setBankAccountNumber(req.getBankAccountNumber().trim());
        }
        if (req.getBankIfsc() != null && !req.getBankIfsc().isBlank()) {
            academy.setBankIfsc(req.getBankIfsc().trim());
        }
        if (req.getUpiId() != null && !req.getUpiId().isBlank()) {
            academy.setUpiId(req.getUpiId().trim());
        }
        academy = academyRepository.save(academy);
        return toResponse(academy, role);
    }

    // ── Programs ──────────────────────────────────────────────────────────

    @Transactional
    public ProgramResponse createProgram(User caller, UUID academyId, CreateProgramRequest req) {
        Academy academy = loadAcademy(academyId);
        requireManager(academyId, caller);
        Program program = programRepository.save(Program.builder()
                .academy(academy)
                .name(req.getName().trim())
                .description(req.getDescription())
                .level(req.getLevel())
                .build());
        return new ProgramResponse(program.getId(), program.getName(), program.getLevel());
    }

    @Transactional(readOnly = true)
    public List<ProgramResponse> listPrograms(UUID academyId) {
        return programRepository.findByAcademyId(academyId).stream()
                .map(p -> new ProgramResponse(p.getId(), p.getName(), p.getLevel()))
                .collect(Collectors.toList());
    }

    // ── Coaches ───────────────────────────────────────────────────────────

    @Transactional
    public CoachResponse addCoach(User caller, UUID academyId, AddCoachRequest req) {
        loadAcademy(academyId);
        requireManager(academyId, caller);

        User coach;
        if (req.getUserId() != null) {
            coach = userRepository.findById(req.getUserId())
                    .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "User not found"));
        } else if (req.getEmail() != null && !req.getEmail().isBlank()) {
            // Signup stores emails lowercased; match that so owners can type any casing.
            coach = userRepository.findByEmail(req.getEmail().trim().toLowerCase())
                    .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "No user with that email"));
        } else {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Provide a userId or email to add a coach");
        }

        if (staffRepository.existsByAcademyIdAndUserId(academyId, coach.getId())) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Already on the roster");
        }
        AcademyStaff.StaffRole role = req.getRole() == null ? AcademyStaff.StaffRole.COACH : req.getRole();
        Academy academy = loadAcademy(academyId);
        staffRepository.save(AcademyStaff.builder()
                .academy(academy).user(coach).role(role).build());
        auditService.log(academyId, caller.getId(), "COACH_ADD", "coach", coach.getId(), "Added coach " + req.getEmail());
        return toCoach(coach, role);
    }

    /** Owner/manager removes a coach from the academy. The owner cannot be removed. */
    @Transactional
    public void removeCoach(User caller, UUID academyId, UUID coachUserId) {
        Academy academy = loadAcademy(academyId);
        requireManager(academyId, caller);
        AcademyStaff staff = staffRepository.findByAcademyIdAndUserId(academyId, coachUserId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Not on the roster"));
        if (staff.getRole() == AcademyStaff.StaffRole.OWNER) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "The owner cannot be removed");
        }
        staffRepository.delete(staff);
        auditService.log(academyId, caller.getId(), "COACH_REMOVE", "coach", coachUserId, "Removed a coach");
    }

    @Transactional(readOnly = true)
    public List<CoachResponse> listCoaches(UUID academyId, User caller) {
        requireStaff(academyId, caller);
        return staffRepository.findByAcademyId(academyId).stream()
                .map(s -> toCoach(s.getUser(), s.getRole()))
                .collect(Collectors.toList());
    }

    // ── Batches ───────────────────────────────────────────────────────────

    /** Create a batch under the academy. Bank/WhatsApp inherited by CircleService. */
    @Transactional
    public CircleResponse createBatch(User caller, UUID academyId, CreateCircleRequest req) {
        loadAcademy(academyId);
        requireManager(academyId, caller);
        req.setAcademyId(academyId);
        return circleService.createCircle(caller, req);
    }

    @Transactional(readOnly = true)
    public List<CircleResponse> listBatches(UUID academyId, User viewer) {
        requireStaff(academyId, viewer);
        return circleRepository.findByAcademyId(academyId).stream()
                .map(c -> circleService.getCircleById(c.getId(), viewer))
                .collect(Collectors.toList());
    }

    // ── Roll-ups ──────────────────────────────────────────────────────────

    @Transactional(readOnly = true)
    public AcademyKpiResponse getKpis(UUID academyId, User caller) {
        AcademyStaff.StaffRole role = staffRepository.findByAcademyIdAndUserId(academyId, caller.getId())
                .map(AcademyStaff::getRole)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.FORBIDDEN, "Not academy staff"));
        boolean canSeeRevenue = role == AcademyStaff.StaffRole.OWNER;

        List<Circle> batches = circleRepository.findByAcademyId(academyId);
        int activeMembers = 0;
        List<String> plans = new ArrayList<>();
        for (Circle c : batches) {
            for (CircleMember m : circleMemberRepository.findByCircleId(c.getId())) {
                if (m.getRole() == CircleMember.CircleRole.MEMBER) activeMembers++;
            }
            plans.add("CIRCLE_" + c.getId() + "_MONTHLY");
        }

        // Revenue is owner-only; coaches/managers get null so the UI hides the card.
        BigDecimal monthly = null;
        if (canSeeRevenue && !plans.isEmpty()) {
            monthly = BigDecimal.ZERO;
            YearMonth now = YearMonth.now();
            LocalDateTime monthStart = now.atDay(1).atStartOfDay();
            for (Payment p : paymentRepository.findByStatusAndPlanIn(Payment.PaymentStatus.SUCCESS, plans)) {
                if (p.getCreatedAt() != null && !p.getCreatedAt().isBefore(monthStart) && p.getAmount() != null) {
                    monthly = monthly.add(BigDecimal.valueOf(p.getAmount()).divide(BigDecimal.valueOf(100)));
                }
            }
        }

        return AcademyKpiResponse.builder()
                .activeMembers(activeMembers)
                .monthlyRevenue(monthly)
                .batchCount(batches.size())
                .programCount(programRepository.findByAcademyId(academyId).size())
                .coachCount((int) staffRepository.findByAcademyId(academyId).stream()
                        .filter(s -> s.getRole() == AcademyStaff.StaffRole.COACH).count())
                .build();
    }

    /** Every student across every batch — fee status, streak and skill stage. */
    @Transactional(readOnly = true)
    public List<StudentRow> getStudents(UUID academyId, User caller) {
        requireStaff(academyId, caller);
        List<StudentRow> rows = new ArrayList<>();
        for (Circle batch : circleRepository.findByAcademyId(academyId)) {
            for (CircleMember m : circleMemberRepository.findByCircleId(batch.getId())) {
                if (m.getRole() != CircleMember.CircleRole.MEMBER) continue;
                User u = m.getUser();
                String stage = skillProfileRepository
                        .findByCircleIdAndUserId(batch.getId(), u.getId())
                        .map(StudentSkillProfile::getCurrentStage).orElse(null);
                var profile = u.getProfile();
                rows.add(new StudentRow(
                        u.getId(),
                        profile != null ? profile.getAlias() : null,
                        profile != null ? profile.getRealName() : null,
                        batch.getId(),
                        batch.getName(),
                        m.getSubscriptionStatus() != null ? m.getSubscriptionStatus().name() : null,
                        u.getStreakCount() != null ? u.getStreakCount() : 0,
                        stage));
            }
        }
        return rows;
    }

    // ── Authorization ─────────────────────────────────────────────────────

    private Academy loadAcademy(UUID academyId) {
        return academyRepository.findById(academyId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Academy not found"));
    }

    /** Caller must be on the academy roster (any role) — gates the read roll-ups. */
    public void requireStaff(UUID academyId, User caller) {
        if (staffRepository.findByAcademyIdAndUserId(academyId, caller.getId()).isEmpty()) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Not academy staff");
        }
    }

    /** Caller must be OWNER or MANAGER of the academy. */
    public void requireManager(UUID academyId, User caller) {
        AcademyStaff.StaffRole role = staffRepository
                .findByAcademyIdAndUserId(academyId, caller.getId())
                .map(AcademyStaff::getRole)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.FORBIDDEN, "Not academy staff"));
        if (role != AcademyStaff.StaffRole.OWNER && role != AcademyStaff.StaffRole.MANAGER) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Owner or manager only");
        }
    }

    // ── Mapping helpers ───────────────────────────────────────────────────

    private AcademyResponse toResponse(Academy a, AcademyStaff.StaffRole role) {
        return AcademyResponse.builder()
                .id(a.getId())
                .name(a.getName())
                .description(a.getDescription())
                .category(a.getCategory())
                .bannerUrl(a.getBannerUrl())
                .lat(a.getLat())
                .lon(a.getLon())
                .ownerId(a.getOwner() != null ? a.getOwner().getId() : null)
                .defaultWhatsappNumber(a.getDefaultWhatsappNumber())
                .hasBankAccount(a.getBankAccountNumber() != null && !a.getBankAccountNumber().isBlank())
                .upiId(a.getUpiId())
                .myRole(role != null ? role.name() : null)
                .createdAt(a.getCreatedAt())
                .build();
    }

    private CoachResponse toCoach(User u, AcademyStaff.StaffRole role) {
        var profile = u.getProfile();
        return new CoachResponse(
                u.getId(),
                profile != null ? profile.getAlias() : null,
                profile != null ? profile.getRealName() : null,
                role.name());
    }

    private static String slugify(String name) {
        return name.toLowerCase().replaceAll("[^a-z0-9]+", "-").replaceAll("(^-|-$)", "");
    }

    // ── Nested response records ───────────────────────────────────────────

    public record ProgramResponse(UUID id, String name, String level) {}

    public record CoachResponse(UUID userId, String alias, String realName, String role) {}

    public record StudentRow(UUID userId, String alias, String realName, UUID batchId,
                             String batchName, String feeStatus, int streak, String stage) {}
}
