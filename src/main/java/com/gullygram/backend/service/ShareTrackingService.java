package com.gullygram.backend.service;

import com.gullygram.backend.entity.ShareClick;
import com.gullygram.backend.repository.ShareClickRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.util.Set;
import java.util.UUID;

/**
 * Tiny pass-through service that owns ShareClick inserts. Lives separately
 * from {@code ShareController} so the API endpoint and the SSR OG endpoint
 * can share the same insert path (and one day, a future signup-attribution
 * job can flip {@code becameUser} via the same repo).
 */
@Service
@RequiredArgsConstructor
@Slf4j
public class ShareTrackingService {

    private final ShareClickRepository shareClickRepository;

    /** Allow-list of entity types accepted at the insert boundary. */
    private static final Set<String> ALLOWED_ENTITY_TYPES = Set.of("circle", "huddle");

    /** Allow-list of sources. New sources need to be added here AND to the
     *  {@code WhatsAppShareButton.ShareSource} union on the frontend. */
    private static final Set<String> ALLOWED_REFS =
            Set.of("broadcast", "rsvp_invite", "reminder", "circle_invite");

    /**
     * Insert one click row. Silent no-op on bad input so the calling
     * controller's redirect / OG render is never blocked by tracking
     * failures — tracking is best-effort.
     */
    public void track(String entityType, UUID entityId, String ref,
                      UUID sharerUserId, String userAgent) {
        if (entityType == null || entityId == null || ref == null) return;
        String normalisedType = entityType.toLowerCase();
        if (!ALLOWED_ENTITY_TYPES.contains(normalisedType)) {
            log.debug("Rejecting share_click with unknown entityType={}", entityType);
            return;
        }
        if (!ALLOWED_REFS.contains(ref)) {
            log.debug("Rejecting share_click with unknown ref={}", ref);
            return;
        }
        try {
            shareClickRepository.save(ShareClick.builder()
                    .entityType(normalisedType)
                    .entityId(entityId)
                    .ref(ref)
                    .sharerUserId(sharerUserId)
                    .userAgent(userAgent == null ? null : userAgent.substring(0, Math.min(userAgent.length(), 1000)))
                    .build());
        } catch (Exception e) {
            // Tracking must never break the user-facing flow.
            log.warn("Failed to record share_click for {}/{} ref={}: {}",
                    entityType, entityId, ref, e.getMessage());
        }
    }
}
