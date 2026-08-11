package com.gullygram.backend.service;

import com.gullygram.backend.dto.response.UserBookingDto;
import com.gullygram.backend.dto.response.UpcomingClassDto;
import com.gullygram.backend.entity.ClassEnrollment;
import com.gullygram.backend.entity.SocietyClass;
import com.gullygram.backend.entity.SocietyMember;
import com.gullygram.backend.entity.User;
import com.gullygram.backend.exception.ResourceNotFoundException;
import com.gullygram.backend.repository.ClassEnrollmentRepository;
import com.gullygram.backend.repository.SocietyClassRepository;
import com.gullygram.backend.repository.SocietyMemberRepository;
import com.gullygram.backend.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
@Slf4j
public class UserEnrollmentService {

    private final ClassEnrollmentRepository classEnrollmentRepository;
    private final SocietyClassRepository classRepository;
    private final SocietyMemberRepository memberRepository;
    private final UserRepository userRepository;

    @Transactional
    public ClassEnrollment enrollInClass(UUID userId, UUID classId) {
        User user = userRepository.findById(userId)
            .orElseThrow(() -> new ResourceNotFoundException("User not found"));

        SocietyClass societyClass = classRepository.findById(classId)
            .orElseThrow(() -> new ResourceNotFoundException("Class not found"));

        // Check if user is enrolled in the sport
        Optional<SocietyMember> member = memberRepository.findBySocietySportIdAndUserId(
            societyClass.getSocietySport().getId(), userId);
        if (member.isEmpty()) {
            throw new ResourceNotFoundException("User is not enrolled in this sport");
        }

        // Check if already enrolled
        Optional<ClassEnrollment> existing = classEnrollmentRepository
            .findByUserIdAndSocietyClassId(userId, classId);
        if (existing.isPresent()) {
            return existing.get();
        }

        ClassEnrollment enrollment = ClassEnrollment.builder()
            .user(user)
            .societyClass(societyClass)
            .status(ClassEnrollment.Status.ENROLLED)
            .build();

        return classEnrollmentRepository.save(enrollment);
    }

    @Transactional
    public void cancelEnrollment(UUID userId, UUID enrollmentId) {
        ClassEnrollment enrollment = classEnrollmentRepository.findById(enrollmentId)
            .orElseThrow(() -> new ResourceNotFoundException("Enrollment not found"));

        if (!enrollment.getUser().getId().equals(userId)) {
            throw new ResourceNotFoundException("Unauthorized");
        }

        enrollment.setStatus(ClassEnrollment.Status.CANCELLED);
        classEnrollmentRepository.save(enrollment);
    }

    @Transactional(readOnly = true)
    public List<UserBookingDto> getUpcomingClasses(UUID userId) {
        // Get all user bookings
        List<UserBookingDto> allBookings = getUserBookings(userId);

        // Filter for upcoming classes only
        return allBookings.stream()
            .filter(booking -> "UPCOMING".equals(booking.getBookingType()))
            .collect(Collectors.toList());
    }

    @Transactional(readOnly = true)
    public List<UserBookingDto> getUserBookings(UUID userId) {
        List<UserBookingDto> bookings = new ArrayList<>();

        // Get all active sports for the user
        List<com.gullygram.backend.entity.SocietySport> userSports = memberRepository.findActiveSportsByUserId(userId);

        // Collect all class IDs for these sports
        java.util.Set<UUID> processedClassIds = new java.util.HashSet<>();

        // Add all classes from sports user is member of
        for (com.gullygram.backend.entity.SocietySport sport : userSports) {
            List<SocietyClass> classes = classRepository.findBySocietySportIdAndDeletedFalse(sport.getId());
            for (SocietyClass societyClass : classes) {
                if (processedClassIds.contains(societyClass.getId())) {
                    continue;
                }
                processedClassIds.add(societyClass.getId());

                String bookingType = getBookingType(societyClass);

                // Check if user has enrollment for this class
                Optional<ClassEnrollment> enrollment = classEnrollmentRepository
                    .findByUserIdAndSocietyClassId(userId, societyClass.getId());

                UserBookingDto booking = UserBookingDto.builder()
                    .enrollmentId(enrollment.map(ClassEnrollment::getId).orElse(null))
                    .classId(societyClass.getId())
                    .className(societyClass.getName())
                    .sportName(societyClass.getSocietySport().getName())
                    .dayOfWeek(societyClass.getDayOfWeek())
                    .startTime(societyClass.getStartTime())
                    .endTime(societyClass.getEndTime())
                    .coachName(societyClass.getCoach() != null && societyClass.getCoach().getProfile() != null
                        ? societyClass.getCoach().getProfile().getRealName() : "Unassigned")
                    .status(enrollment.isPresent() ? enrollment.get().getStatus().toString() : "AUTO_AVAILABLE")
                    .bookingType(bookingType)
                    .enrollmentCount(getClassEnrollmentCount(societyClass.getId()))
                    .maxStudents(societyClass.getMaxStudents())
                    .enrolledAt(enrollment.map(e -> e.getEnrolledAt().toString()).orElse(null))
                    .build();

                bookings.add(booking);
            }
        }

        return bookings.stream()
            .sorted((a, b) -> {
                // Sort by booking type: IN_PROGRESS -> UPCOMING -> PAST
                int typeOrder = getTypeOrder(a.getBookingType()) - getTypeOrder(b.getBookingType());
                if (typeOrder != 0) return typeOrder;
                return a.getStartTime().compareTo(b.getStartTime());
            })
            .collect(Collectors.toList());
    }

    private String getBookingType(SocietyClass societyClass) {
        LocalDateTime now = LocalDateTime.now();
        LocalTime currentTime = now.toLocalTime();
        String currentDay = now.getDayOfWeek().toString();

        // Check if class is in progress (same day, within time range)
        if (currentDay.equals(societyClass.getDayOfWeek())) {
            if (currentTime.isAfter(societyClass.getStartTime()) &&
                currentTime.isBefore(societyClass.getEndTime())) {
                return "IN_PROGRESS";
            }
            // Check if class is past (same day, after end time)
            if (currentTime.isAfter(societyClass.getEndTime())) {
                return "PAST";
            }
        }

        // Check if class day is past
        int classDay = getDayIndex(societyClass.getDayOfWeek());
        int currentDayIndex = now.getDayOfWeek().getValue() % 7;

        if (classDay < currentDayIndex) {
            return "PAST";
        }

        return "UPCOMING";
    }

    private int getTypeOrder(String bookingType) {
        return switch (bookingType) {
            case "IN_PROGRESS" -> 0;
            case "UPCOMING" -> 1;
            case "PAST" -> 2;
            default -> 3;
        };
    }

    private int getDayIndex(String dayName) {
        return switch (dayName) {
            case "MONDAY" -> 1;
            case "TUESDAY" -> 2;
            case "WEDNESDAY" -> 3;
            case "THURSDAY" -> 4;
            case "FRIDAY" -> 5;
            case "SATURDAY" -> 6;
            case "SUNDAY" -> 0;
            default -> -1;
        };
    }

    private int getClassEnrollmentCount(UUID classId) {
        return (int) classEnrollmentRepository.countByClassIdAndStatusNot(classId, ClassEnrollment.Status.CANCELLED);
    }

    @Transactional(readOnly = true)
    public List<UpcomingClassDto> getSportUpcomingClasses(UUID societyId, UUID sportId, int daysAhead) {
        List<SocietyClass> classes = classRepository.findBySocietySportIdAndDeletedFalse(sportId);

        return classes.stream()
            .filter(c -> isWithinDaysAhead(c, daysAhead))
            .map(this::toUpcomingClassDto)
            .sorted((a, b) -> {
                int dayOrder = getDayIndex(a.getDayOfWeek()) - getDayIndex(b.getDayOfWeek());
                if (dayOrder != 0) return dayOrder;
                return a.getStartTime().compareTo(b.getStartTime());
            })
            .collect(Collectors.toList());
    }

    private boolean isWithinDaysAhead(SocietyClass societyClass, int daysAhead) {
        LocalDateTime now = LocalDateTime.now();
        LocalDateTime endDate = now.plusDays(daysAhead);

        int classDay = getDayIndex(societyClass.getDayOfWeek());
        int currentDay = now.getDayOfWeek().getValue() % 7;

        if (classDay > currentDay) {
            return true;
        }
        if (classDay < currentDay) {
            return false;
        }

        // Same day - check if after current time
        return societyClass.getStartTime().isAfter(now.toLocalTime());
    }

    private UpcomingClassDto toUpcomingClassDto(SocietyClass societyClass) {
        List<String> coachNames = Collections.emptyList();
        if (societyClass.getCoach() != null) {
            if (societyClass.getCoach().getProfile() != null && societyClass.getCoach().getProfile().getRealName() != null) {
                coachNames = Collections.singletonList(societyClass.getCoach().getProfile().getRealName());
            } else if (societyClass.getCoach().getEmail() != null) {
                coachNames = Collections.singletonList(societyClass.getCoach().getEmail());
            }
        }

        return UpcomingClassDto.builder()
            .classId(societyClass.getId())
            .className(societyClass.getName())
            .dayOfWeek(societyClass.getDayOfWeek())
            .startTime(societyClass.getStartTime())
            .endTime(societyClass.getEndTime())
            .coachNames(coachNames)
            .enrollmentCount(getClassEnrollmentCount(societyClass.getId()))
            .maxStudents(societyClass.getMaxStudents())
            .build();
    }
}
