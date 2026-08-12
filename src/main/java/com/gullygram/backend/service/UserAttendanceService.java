package com.gullygram.backend.service;

import com.gullygram.backend.dto.response.AttendedClassDto;
import com.gullygram.backend.dto.response.UpcomingClassDto;
import com.gullygram.backend.dto.response.AttendanceSummaryDto;
import com.gullygram.backend.entity.SocietyAttendance;
import com.gullygram.backend.entity.SocietyClass;
import com.gullygram.backend.entity.SocietyMember;
import com.gullygram.backend.entity.SocietySport;
import com.gullygram.backend.exception.ResourceNotFoundException;
import com.gullygram.backend.repository.SocietyAttendanceRepository;
import com.gullygram.backend.repository.SocietyClassRepository;
import com.gullygram.backend.repository.SocietyMemberRepository;
import com.gullygram.backend.repository.SocietySportRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
@Slf4j
public class UserAttendanceService {

    private final SocietyAttendanceRepository attendanceRepository;
    private final SocietyClassRepository classRepository;
    private final SocietyMemberRepository memberRepository;
    private final SocietySportRepository sportRepository;

    @Transactional(readOnly = true)
    public List<AttendedClassDto> getAttendedClasses(UUID userId, UUID sportId, int limit) {
        SocietySport sport = sportRepository.findById(sportId)
            .orElseThrow(() -> new ResourceNotFoundException("Sport not found"));

        List<SocietyAttendance> attendances = attendanceRepository.findLiveHistory(sportId, userId)
            .stream()
            .limit(limit)
            .toList();

        List<AttendedClassDto> results = new ArrayList<>();
        for (SocietyAttendance attendance : attendances) {
            SocietyClass societyClass = null;
            if (attendance.getSession() != null) {
                societyClass = attendance.getSession().getSocietyClass();
            }

            String className = societyClass != null ? societyClass.getName() : "Class";
            String coachName = societyClass != null && societyClass.getCoach() != null
                && societyClass.getCoach().getProfile() != null
                ? societyClass.getCoach().getProfile().getRealName() : "Coach";

            results.add(AttendedClassDto.builder()
                .classId(societyClass != null ? societyClass.getId() : null)
                .className(className)
                .sportName(sport.getName())
                .attendanceDate(attendance.getSessionDate())
                .status(attendance.getStatus() != null ? attendance.getStatus() : "PRESENT")
                .coachName(coachName)
                .build());
        }

        return results;
    }

    @Transactional(readOnly = true)
    public List<UpcomingClassDto> getUpcomingClasses(UUID userId, UUID sportId, int daysAhead) {
        SocietySport sport = sportRepository.findById(sportId)
            .orElseThrow(() -> new ResourceNotFoundException("Sport not found"));

        // Show the sport's classes if the caller OR any child they manage is
        // enrolled in it — a parent's roster rows hold the children, not them.
        boolean enrolled = memberRepository
            .findForUserAndManaged(sport.getSociety().getId(), userId).stream()
            .anyMatch(m -> m.getSocietySport().getId().equals(sportId));
        if (!enrolled) {
            return new ArrayList<>();
        }

        LocalDate today = LocalDate.now();
        LocalDate endDate = today.plusDays(daysAhead);

        List<SocietyClass> classes = classRepository.findBySocietySportIdAndDeletedFalse(sportId);

        List<UpcomingClassDto> results = new ArrayList<>();
        for (SocietyClass societyClass : classes) {
            String dayOfWeek = societyClass.getDayOfWeek();

            List<String> coachNames = new ArrayList<>();
            if (societyClass.getCoach() != null && societyClass.getCoach().getProfile() != null) {
                coachNames.add(societyClass.getCoach().getProfile().getRealName());
            }

            results.add(UpcomingClassDto.builder()
                .classId(societyClass.getId())
                .className(societyClass.getName())
                .dayOfWeek(dayOfWeek)
                .startTime(societyClass.getStartTime())
                .endTime(societyClass.getEndTime())
                .coachNames(coachNames)
                .enrollmentCount(getEnrollmentCount(societyClass.getId()))
                .maxStudents(societyClass.getMaxStudents())
                .build());
        }

        return results;
    }

    @Transactional(readOnly = true)
    public AttendanceSummaryDto getAttendanceSummary(UUID userId, UUID sportId) {
        SocietySport sport = sportRepository.findById(sportId)
            .orElseThrow(() -> new ResourceNotFoundException("Sport not found"));

        List<SocietyAttendance> attendances = attendanceRepository.findLiveHistory(sportId, userId);

        int totalAttended = (int) attendances.stream()
            .filter(a -> "PRESENT".equals(a.getStatus()) || a.getStatus() == null)
            .count();
        int totalLate = (int) attendances.stream()
            .filter(a -> "LATE".equals(a.getStatus()))
            .count();
        int totalMissed = 0;

        double attendanceRate = attendances.isEmpty() ? 0.0
            : (double) (totalAttended + totalLate) / attendances.size() * 100;

        LocalDate lastAttended = attendances.stream()
            .map(SocietyAttendance::getSessionDate)
            .max(LocalDate::compareTo)
            .orElse(null);

        Optional<SocietyMember> member = memberRepository.findBySocietySportIdAndUserId(sportId, userId);
        int sessionsRemaining = 0;
        if (member.isPresent()) {
            sessionsRemaining = getBalance(member.get());
        }

        return AttendanceSummaryDto.builder()
            .totalAttended(totalAttended + totalLate)
            .totalMissed(totalMissed)
            .attendanceRate(Math.round(attendanceRate * 100.0) / 100.0)
            .lastAttended(lastAttended)
            .sessionsRemaining(sessionsRemaining)
            .build();
    }

    private int getEnrollmentCount(UUID classId) {
        SocietyClass societyClass = classRepository.findById(classId)
            .orElseThrow(() -> new ResourceNotFoundException("Class not found"));

        return (int) memberRepository.findBySociety(societyClass.getSociety().getId())
            .stream()
            .filter(m -> m.getSocietySport().getId().equals(societyClass.getSocietySport().getId())
                && m.getStatus().name().equals("TRIAL") || m.getStatus().name().equals("ENROLLED"))
            .count();
    }

    private int getBalance(SocietyMember member) {
        // Balance calculation would be implemented similar to SocietyAttendanceService
        // For now, returning 0 as placeholder
        return 0;
    }
}
