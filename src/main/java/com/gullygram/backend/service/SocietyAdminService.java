package com.gullygram.backend.service;

import com.gullygram.backend.dto.request.SocietyRequest;
import com.gullygram.backend.dto.response.SocietyResponse;
import com.gullygram.backend.entity.EnrollmentRequest;
import com.gullygram.backend.entity.Society;
import com.gullygram.backend.entity.SocietyMember;
import com.gullygram.backend.entity.SocietySport;
import com.gullygram.backend.entity.SocietySportStage;
import com.gullygram.backend.exception.BadRequestException;
import com.gullygram.backend.exception.ResourceNotFoundException;
import com.gullygram.backend.repository.EnrollmentRequestRepository;
import com.gullygram.backend.repository.SocietyAttendanceRepository;
import com.gullygram.backend.repository.SocietyMemberRepository;
import com.gullygram.backend.repository.SocietyRepository;
import com.gullygram.backend.repository.SocietySessionGrantRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/** Admin CRUD for societies. Deletes are soft so future references never break. */
@Service
@RequiredArgsConstructor
public class SocietyAdminService {

    private final SocietyRepository societyRepository;
    private final SocietyMemberRepository societyMemberRepository;
    private final EnrollmentRequestRepository enrollmentRequestRepository;
    private final SocietyAttendanceRepository attendanceRepository;
    private final SocietySessionGrantRepository grantRepository;

    @Transactional(readOnly = true)
    public Page<SocietyResponse> list(String search, int page, int size) {
        var pageable = PageRequest.of(page, size, Sort.by(Sort.Direction.DESC, "createdAt"));
        Page<Society> societies = StringUtils.hasText(search)
            ? societyRepository.findByDeletedFalseAndNameContainingIgnoreCase(search.trim(), pageable)
            : societyRepository.findByDeletedFalse(pageable);
        // One grouped count for the whole page — the badge is what makes a
        // waiting queue discoverable at all.
        Map<UUID, Long> pending = pendingCounts();
        return societies.map(s -> SocietyResponse.from(s, pending.getOrDefault(s.getId(), 0L)));
    }

    @Transactional(readOnly = true)
    public SocietyResponse get(UUID id) {
        Society society = find(id);
        return SocietyResponse.from(society, enrollmentRequestRepository
            .countBySocietyIdAndStatus(id, EnrollmentRequest.Status.PENDING));
    }

    /** Pending request count per society, for list badges. */
    private Map<UUID, Long> pendingCounts() {
        Map<UUID, Long> counts = new HashMap<>();
        for (Object[] row : enrollmentRequestRepository
                .countByStatusGroupedBySociety(EnrollmentRequest.Status.PENDING)) {
            counts.put((UUID) row[0], (Long) row[1]);
        }
        return counts;
    }

    /** Total pending requests across all societies — the dashboard tile. */
    public long countPendingRequests() {
        return pendingCounts().values().stream().mapToLong(Long::longValue).sum();
    }

    @Transactional
    public SocietyResponse create(UUID adminId, SocietyRequest request) {
        if (societyRepository.existsByNameIgnoreCaseAndDeletedFalse(request.getName().trim())) {
            throw new BadRequestException("A society with this name already exists");
        }
        Society society = Society.builder()
            .name(request.getName().trim())
            .fullAddress(request.getFullAddress().trim())
            .bannerUrl(request.getBannerUrl())
            .createdBy(adminId)
            .build();
        reconcileSports(society, request);
        return SocietyResponse.from(societyRepository.save(society));
    }

    @Transactional
    public SocietyResponse update(UUID id, SocietyRequest request) {
        Society society = find(id);
        String newName = request.getName().trim();
        if (!society.getName().equalsIgnoreCase(newName)
                && societyRepository.existsByNameIgnoreCaseAndDeletedFalse(newName)) {
            throw new BadRequestException("A society with this name already exists");
        }
        society.setName(newName);
        society.setFullAddress(request.getFullAddress().trim());
        society.setBannerUrl(request.getBannerUrl());
        reconcileSports(society, request);
        return SocietyResponse.from(societyRepository.save(society));
    }

    /**
     * Reconcile the society's sports against the request: entries with an id
     * update the existing sport, new entries are added, and existing sports not
     * in the request are removed (which cascades away any coach tags for them).
     */
    private void reconcileSports(Society society, SocietyRequest request) {
        Map<UUID, SocietySport> existing = new HashMap<>();
        for (SocietySport s : society.getSports()) {
            existing.put(s.getId(), s);
        }
        Set<UUID> keep = new HashSet<>();
        for (SocietyRequest.SportEntry entry : request.getSports()) {
            int classes = entry.getClassCount() != null ? entry.getClassCount() : 0;
            if (entry.getId() != null && existing.containsKey(entry.getId())) {
                SocietySport sport = existing.get(entry.getId());
                sport.setName(entry.getName().trim());
                sport.setLogoUrl(entry.getLogoUrl());
                sport.setClassCount(classes);
                reconcileStages(sport, entry.getStages());
                keep.add(sport.getId());
            } else {
                SocietySport sport = SocietySport.builder()
                    .society(society)
                    .name(entry.getName().trim())
                    .logoUrl(entry.getLogoUrl())
                    .classCount(classes)
                    .build();
                reconcileStages(sport, entry.getStages());
                society.getSports().add(sport);
            }
        }
        // Removal is destructive: orphanRemoval cascades the society_sports row
        // away, taking its roster, attendance and grants with it. Refuse if there
        // is any history at all — an INACTIVE member still carries a season of
        // attendance, and losing that to a dropdown edit is not recoverable.
        for (SocietySport s : society.getSports()) {
            if (s.getId() == null || keep.contains(s.getId())) continue;
            if (societyMemberRepository.existsBySocietySportIdAndStatusNot(
                    s.getId(), SocietyMember.Status.INACTIVE)) {
                throw new BadRequestException(
                    "Cannot remove " + s.getName() + " — it still has members. "
                        + "Mark them inactive first.");
            }
            if (attendanceRepository.existsBySocietySportId(s.getId())
                    || grantRepository.existsBySocietyMemberSocietySportId(s.getId())) {
                throw new BadRequestException(
                    "Cannot remove " + s.getName() + " — it has attendance or session history. "
                        + "Removing it would delete those records.");
            }
        }
        society.getSports().removeIf(s -> s.getId() != null && !keep.contains(s.getId()));
    }

    /**
     * Replace a sport's ladder with the submitted names, in order.
     *
     * <p>A null list means "not supplied" and leaves the existing ladder alone, so
     * a client that doesn't know about ladders can't wipe them. Rungs are matched
     * by name, so an unchanged rung keeps its row and any child sitting on it is
     * unaffected by a reorder.
     */
    private void reconcileStages(SocietySport sport, java.util.List<String> stages) {
        if (stages == null) return;

        java.util.List<String> cleaned = stages.stream()
            .filter(java.util.Objects::nonNull)
            .map(String::trim)
            .filter(s -> !s.isEmpty())
            .distinct()
            .toList();

        Map<String, SocietySportStage> byName = new HashMap<>();
        for (SocietySportStage existing : sport.getStages()) {
            byName.put(existing.getName().toLowerCase(), existing);
        }

        java.util.List<SocietySportStage> rebuilt = new java.util.ArrayList<>();
        for (int i = 0; i < cleaned.size(); i++) {
            String name = cleaned.get(i);
            SocietySportStage stage = byName.get(name.toLowerCase());
            if (stage == null) {
                stage = SocietySportStage.builder().societySport(sport).name(name).build();
            }
            stage.setName(name);
            stage.setPosition(i);
            rebuilt.add(stage);
        }
        sport.getStages().clear();
        sport.getStages().addAll(rebuilt);
    }

    @Transactional
    public void delete(UUID id) {
        Society society = find(id);
        society.setDeleted(true);
        societyRepository.save(society);
    }

    public long countActive() {
        return societyRepository.countByDeletedFalse();
    }

    private Society find(UUID id) {
        return societyRepository.findByIdAndDeletedFalse(id)
            .orElseThrow(() -> new ResourceNotFoundException("Society not found"));
    }
}
