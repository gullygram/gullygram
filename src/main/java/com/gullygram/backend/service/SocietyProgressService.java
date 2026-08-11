package com.gullygram.backend.service;

import com.gullygram.backend.entity.*;
import com.gullygram.backend.exception.BadRequestException;
import com.gullygram.backend.exception.ResourceNotFoundException;
import com.gullygram.backend.repository.*;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

/**
 * A roster member's rung on their sport's progression ladder.
 *
 * <p>The rung is stored as a stage <em>name</em>, so renaming or reordering a
 * ladder cannot silently relabel children. Every promotion also writes a history
 * row, which is what lets the parent view say "Confident since 12 March" instead
 * of showing a value with no story.
 */
@Service
@RequiredArgsConstructor
@Slf4j
public class SocietyProgressService {

    private final SocietySportRepository societySportRepository;
    private final SocietyMemberRepository societyMemberRepository;
    private final SocietyMemberProgressRepository progressRepository;
    private final SocietyMemberProgressHistoryRepository historyRepository;
    private final NotificationService notificationService;

    /** The ordered ladder for a sport. Empty means no progression configured. */
    @Transactional(readOnly = true)
    public List<String> ladder(UUID societySportId) {
        SocietySport sport = societySportRepository.findById(societySportId)
            .orElseThrow(() -> new ResourceNotFoundException("Sport not found"));
        return sport.getStages().stream()
            .sorted(java.util.Comparator.comparing(SocietySportStage::getPosition))
            .map(SocietySportStage::getName)
            .toList();
    }

    /**
     * Move a member to a rung of their sport's ladder.
     *
     * <p>The stage must exist in the ladder — a free-text level would make the
     * parent-facing ladder view meaningless, since there would be nothing to
     * place the child against.
     */
    @Transactional
    public ProgressView promote(UUID societySportId, UUID userId, String stage,
                                String note, UUID changedBy) {
        SocietyMember member = societyMemberRepository
            .findBySocietySportIdAndUserId(societySportId, userId)
            .orElseThrow(() -> new ResourceNotFoundException("That person is not on this sport's roster"));

        List<String> rungs = ladder(societySportId);
        if (rungs.isEmpty()) {
            throw new BadRequestException(
                "No ladder is defined for this sport — add its stages in the society form first");
        }
        String resolved = rungs.stream()
            .filter(r -> r.equalsIgnoreCase(stage == null ? "" : stage.trim()))
            .findFirst()
            .orElseThrow(() -> new BadRequestException("\"" + stage + "\" is not a stage of this ladder"));

        SocietyMemberProgress progress = progressRepository.findBySocietyMemberId(member.getId())
            .orElseGet(() -> SocietyMemberProgress.builder().societyMember(member).build());

        boolean changed = !resolved.equals(progress.getCurrentStage());
        progress.setCurrentStage(resolved);
        progress.setNote(note != null && !note.isBlank() ? note.trim() : null);
        progress.setUpdatedBy(changedBy);
        progressRepository.save(progress);

        // Only a real move is worth a history row and a parent alert; re-saving
        // the same rung with a tweaked note is not a promotion.
        if (changed) {
            historyRepository.save(SocietyMemberProgressHistory.builder()
                .societyMemberId(member.getId())
                .stage(resolved)
                .note(progress.getNote())
                .changedBy(changedBy)
                .build());
            notifyGuardian(member, resolved);
        }

        return view(member, resolved, progress.getUpdatedAt(), rungs);
    }

    @Transactional(readOnly = true)
    public List<HistoryEntry> history(UUID societyMemberId) {
        return historyRepository.findBySocietyMemberIdOrderByCreatedAtDesc(societyMemberId).stream()
            .map(h -> new HistoryEntry(h.getStage(), h.getNote(), h.getCreatedAt()))
            .toList();
    }

    /** When a member reached their current rung, or null if never promoted. */
    @Transactional(readOnly = true)
    public LocalDateTime reachedAt(UUID societyMemberId, String stage) {
        if (stage == null) return null;
        return historyRepository.findBySocietyMemberIdOrderByCreatedAtDesc(societyMemberId).stream()
            .filter(h -> stage.equals(h.getStage()))
            .map(SocietyMemberProgressHistory::getCreatedAt)
            .findFirst()   // newest first, so this is the most recent time they reached it
            .orElse(null);
    }

    private ProgressView view(SocietyMember member, String stage, LocalDateTime at, List<String> rungs) {
        int index = rungs.indexOf(stage);
        return new ProgressView(
            member.getId(),
            stage,
            index >= 0 ? index + 1 : null,
            rungs.size(),
            index >= 0 && index + 1 < rungs.size() ? rungs.get(index + 1) : null,
            at
        );
    }

    /**
     * Tell the guardian their child levelled up. Fire-and-forget — losing the
     * notification must not lose the promotion.
     */
    private void notifyGuardian(SocietyMember member, String stage) {
        User guardian = member.getUser().getManagedBy();
        if (guardian == null) return;
        try {
            String name = member.getUser().getProfile() != null
                ? member.getUser().getProfile().getRealName() : "Your child";
            notificationService.createInApp(guardian.getId(),
                Notification.NotificationType.SKILL_LEVEL_UP, null,
                "SOCIETY_PROGRESS", member.getId(),
                name + " reached " + stage + " in " + member.getSocietySport().getName() + "!");
        } catch (Exception e) {
            log.warn("Could not notify guardian of progress for member {}: {}",
                member.getId(), e.getMessage());
        }
    }

    public record ProgressView(UUID memberId, String currentStage, Integer rung, int totalRungs,
                               String nextStage, LocalDateTime updatedAt) {}

    public record HistoryEntry(String stage, String note, LocalDateTime at) {}
}
