package com.gullygram.backend.service;

import com.gullygram.backend.dto.request.AddCoachRequest;
import com.gullygram.backend.dto.request.CreateAcademyRequest;
import com.gullygram.backend.dto.response.AcademyKpiResponse;
import com.gullygram.backend.dto.response.AcademyResponse;
import com.gullygram.backend.entity.Academy;
import com.gullygram.backend.entity.AcademyStaff;
import com.gullygram.backend.entity.Circle;
import com.gullygram.backend.entity.CircleMember;
import com.gullygram.backend.entity.Payment;
import com.gullygram.backend.entity.User;
import com.gullygram.backend.repository.AcademyRepository;
import com.gullygram.backend.repository.AcademyStaffRepository;
import com.gullygram.backend.repository.CircleMemberRepository;
import com.gullygram.backend.repository.CircleRepository;
import com.gullygram.backend.repository.PaymentRepository;
import com.gullygram.backend.repository.ProgramRepository;
import com.gullygram.backend.repository.StudentSkillProfileRepository;
import com.gullygram.backend.repository.UserRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.web.server.ResponseStatusException;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class AcademyServiceTest {

    @Mock private AcademyRepository academyRepository;
    @Mock private AcademyStaffRepository staffRepository;
    @Mock private ProgramRepository programRepository;
    @Mock private CircleRepository circleRepository;
    @Mock private CircleMemberRepository circleMemberRepository;
    @Mock private PaymentRepository paymentRepository;
    @Mock private StudentSkillProfileRepository skillProfileRepository;
    @Mock private UserRepository userRepository;
    @Mock private CircleService circleService;

    @InjectMocks private AcademyService academyService;

    private User owner;

    @BeforeEach
    void setUp() {
        owner = User.builder().id(UUID.randomUUID()).build(); // accountType defaults to INDIVIDUAL
    }

    private CreateAcademyRequest req() {
        CreateAcademyRequest r = new CreateAcademyRequest();
        r.setName("AquaForce");
        r.setLat(12.97);
        r.setLon(77.75);
        return r;
    }

    @Test
    void createAcademy_addsOwnerStaff_andPromotesAccountToCompany() {
        when(academyRepository.existsByName("AquaForce")).thenReturn(false);
        when(academyRepository.save(any(Academy.class))).thenAnswer(i -> i.getArgument(0));

        AcademyResponse res = academyService.createAcademy(owner, req());

        assertEquals("OWNER", res.getMyRole());
        assertEquals(User.AccountType.COMPANY, owner.getAccountType());
        verify(userRepository).save(owner);

        ArgumentCaptor<AcademyStaff> staff = ArgumentCaptor.forClass(AcademyStaff.class);
        verify(staffRepository).save(staff.capture());
        assertEquals(AcademyStaff.StaffRole.OWNER, staff.getValue().getRole());
        assertEquals(owner, staff.getValue().getUser());
    }

    @Test
    void createAcademy_duplicateName_throws() {
        when(academyRepository.existsByName("AquaForce")).thenReturn(true);
        assertThrows(ResponseStatusException.class, () -> academyService.createAcademy(owner, req()));
        verify(academyRepository, never()).save(any());
    }

    @Test
    void addCoach_whenCallerNotStaff_isForbidden() {
        UUID academyId = UUID.randomUUID();
        when(academyRepository.findById(academyId)).thenReturn(Optional.of(new Academy()));
        when(staffRepository.findByAcademyIdAndUserId(academyId, owner.getId())).thenReturn(Optional.empty());

        AddCoachRequest req = new AddCoachRequest();
        req.setUserId(UUID.randomUUID());

        assertThrows(ResponseStatusException.class,
                () -> academyService.addCoach(owner, academyId, req));
    }

    @Test
    void addCoach_whenCallerIsPlainCoach_isForbidden() {
        UUID academyId = UUID.randomUUID();
        when(academyRepository.findById(academyId)).thenReturn(Optional.of(new Academy()));
        AcademyStaff coachStaff = AcademyStaff.builder().role(AcademyStaff.StaffRole.COACH).build();
        when(staffRepository.findByAcademyIdAndUserId(academyId, owner.getId()))
                .thenReturn(Optional.of(coachStaff));

        AddCoachRequest req = new AddCoachRequest();
        req.setUserId(UUID.randomUUID());

        assertThrows(ResponseStatusException.class,
                () -> academyService.addCoach(owner, academyId, req));
    }

    @Test
    void getKpis_asCoach_hidesRevenue() {
        UUID academyId = UUID.randomUUID();
        Circle batch = Circle.builder().id(UUID.randomUUID()).name("Dolphins").build();
        when(circleRepository.findByAcademyId(academyId)).thenReturn(List.of(batch));
        when(circleMemberRepository.findByCircleId(batch.getId())).thenReturn(List.of());
        when(programRepository.findByAcademyId(academyId)).thenReturn(List.of());
        when(staffRepository.findByAcademyId(academyId)).thenReturn(List.of());
        // Caller is a COACH → revenue must be null, payments never queried.
        when(staffRepository.findByAcademyIdAndUserId(academyId, owner.getId()))
                .thenReturn(Optional.of(AcademyStaff.builder().role(AcademyStaff.StaffRole.COACH).build()));

        AcademyKpiResponse kpi = academyService.getKpis(academyId, owner);

        assertNull(kpi.getMonthlyRevenue(), "coach must not see revenue");
        verify(paymentRepository, never()).findByStatusAndPlanIn(any(), any());
    }

    @Test
    void getStudents_whenCallerNotStaff_isForbidden() {
        UUID academyId = UUID.randomUUID();
        when(staffRepository.findByAcademyIdAndUserId(academyId, owner.getId())).thenReturn(Optional.empty());
        assertThrows(ResponseStatusException.class, () -> academyService.getStudents(academyId, owner));
    }

    @Test
    void getKpis_aggregatesMembersRevenueAndCounts() {
        UUID academyId = UUID.randomUUID();
        Circle batch = Circle.builder().id(UUID.randomUUID()).name("Dolphins").build();
        when(circleRepository.findByAcademyId(academyId)).thenReturn(List.of(batch));

        CircleMember member = CircleMember.builder().role(CircleMember.CircleRole.MEMBER).build();
        CircleMember ownerM = CircleMember.builder().role(CircleMember.CircleRole.OWNER).build();
        when(circleMemberRepository.findByCircleId(batch.getId())).thenReturn(List.of(member, ownerM));

        Payment paid = Payment.builder()
                .status(Payment.PaymentStatus.SUCCESS)
                .amount(200000L) // ₹2000 in paise
                .createdAt(LocalDateTime.now())
                .build();
        when(paymentRepository.findByStatusAndPlanIn(eq(Payment.PaymentStatus.SUCCESS), any()))
                .thenReturn(List.of(paid));

        when(programRepository.findByAcademyId(academyId)).thenReturn(List.of());
        AcademyStaff coach = AcademyStaff.builder().role(AcademyStaff.StaffRole.COACH).build();
        when(staffRepository.findByAcademyId(academyId)).thenReturn(List.of(coach));
        // Caller must be staff (read gate).
        when(staffRepository.findByAcademyIdAndUserId(academyId, owner.getId()))
                .thenReturn(Optional.of(AcademyStaff.builder().role(AcademyStaff.StaffRole.OWNER).build()));

        AcademyKpiResponse kpi = academyService.getKpis(academyId, owner);

        assertEquals(1, kpi.getActiveMembers());
        assertEquals(1, kpi.getBatchCount());
        assertEquals(1, kpi.getCoachCount());
        assertEquals(0, kpi.getProgramCount());
        assertEquals(0, new BigDecimal("2000").compareTo(kpi.getMonthlyRevenue()));
    }
}
