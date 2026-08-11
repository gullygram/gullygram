package com.gullygram.backend.controller;

import com.gullygram.backend.entity.Circle;
import com.gullygram.backend.entity.Huddle;
import com.gullygram.backend.repository.CircleRepository;
import com.gullygram.backend.repository.HuddleRepository;
import com.gullygram.backend.service.ShareTrackingService;
import jakarta.servlet.http.HttpServletRequest;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.time.format.DateTimeFormatter;
import java.util.Map;
import java.util.UUID;

/**
 * Server-side endpoints for shared WhatsApp links.
 *
 * <p>Two responsibilities, one controller because they share a payload:
 *
 * <ul>
 *   <li><b>{@code GET /share/c/{id}} and {@code GET /share/h/{id}}</b> —
 *       OG-preview SSR. Returns a tiny HTML page with og:title/description/image
 *       so WhatsApp renders a preview card when the link is pasted, then
 *       redirects the user into the SPA after 0s. Logs one {@link
 *       com.gullygram.backend.entity.ShareClick} row on the way in so we know
 *       a tap happened, regardless of whether the user has the app installed.</li>
 *   <li><b>{@code POST /api/share/click}</b> — fallback tracking endpoint for
 *       in-app sharing events that bypass the SSR path (e.g. the share button
 *       fires a beacon directly).</li>
 * </ul>
 *
 * <p>Both endpoints are intentionally public — no auth header required.
 * Anonymous tracking is the point.
 */
@RestController
@RequiredArgsConstructor
@Slf4j
public class ShareController {

    private final HuddleRepository huddleRepository;
    private final CircleRepository circleRepository;
    private final ShareTrackingService shareTrackingService;

    @Value("${app.share.web-base-url:http://localhost:5173}")
    private String webBaseUrl;

    @Value("${app.share.default-og-image:}")
    private String defaultOgImage;

    private static final DateTimeFormatter HUDDLE_TIME_FMT =
            DateTimeFormatter.ofPattern("EEE d MMM, h:mm a");

    /**
     * OG-preview + redirect for a shared Huddle link.
     * URL shape: {@code /share/h/{id}?ref=wa&src=rsvp_invite&u={sharerId}}
     */
    @GetMapping(value = "/share/h/{id}", produces = MediaType.TEXT_HTML_VALUE)
    public ResponseEntity<String> shareHuddle(@PathVariable UUID id,
                                              @RequestParam(name = "ref", required = false) String ref,
                                              @RequestParam(name = "src", required = false) String src,
                                              @RequestParam(name = "u", required = false) UUID sharerId,
                                              HttpServletRequest request) {
        Huddle h = huddleRepository.findById(id).orElse(null);

        // Track every WhatsApp-origin tap whether or not we recognise the huddle.
        if ("wa".equalsIgnoreCase(ref) && src != null) {
            shareTrackingService.track("huddle", id, src, sharerId, request.getHeader("User-Agent"));
        }

        String title;
        String description;
        if (h != null) {
            title = h.getTitle() + " — Gullygram";
            String when = h.getStartTime() != null ? HUDDLE_TIME_FMT.format(h.getStartTime()) : "Soon";
            String where = h.getLocationName() != null ? h.getLocationName() : "Nearby";
            description = when + " · " + where + ". Join the crew.";
        } else {
            title = "Gullygram Huddle";
            description = "Join a local sports huddle.";
        }
        String redirect = webBaseUrl + "/huddles/" + id;
        String image = (h != null && h.getPhotoUrl() != null && !h.getPhotoUrl().isBlank())
                ? h.getPhotoUrl()
                : (defaultOgImage.isBlank() ? null : defaultOgImage);
        return ResponseEntity.ok()
                .contentType(MediaType.TEXT_HTML)
                .body(buildOgHtml(title, description, image, redirect));
    }

    /**
     * OG-preview + redirect for a shared Circle link.
     */
    @GetMapping(value = "/share/c/{id}", produces = MediaType.TEXT_HTML_VALUE)
    public ResponseEntity<String> shareCircle(@PathVariable UUID id,
                                              @RequestParam(name = "ref", required = false) String ref,
                                              @RequestParam(name = "src", required = false) String src,
                                              @RequestParam(name = "u", required = false) UUID sharerId,
                                              HttpServletRequest request) {
        Circle c = circleRepository.findById(id).orElse(null);

        if ("wa".equalsIgnoreCase(ref) && src != null) {
            shareTrackingService.track("circle", id, src, sharerId, request.getHeader("User-Agent"));
        }

        String title;
        String description;
        if (c != null) {
            title = c.getName() + " — Gullygram";
            description = c.getDescription() != null ? c.getDescription() : "Join this Gullygram circle.";
        } else {
            title = "Gullygram Circle";
            description = "Join a local sports circle.";
        }
        String redirect = webBaseUrl + "/circles/" + id;
        String image = (c != null && c.getBannerUrl() != null && !c.getBannerUrl().isBlank())
                ? c.getBannerUrl()
                : (defaultOgImage.isBlank() ? null : defaultOgImage);
        return ResponseEntity.ok()
                .contentType(MediaType.TEXT_HTML)
                .body(buildOgHtml(title, description, image, redirect));
    }

    /**
     * Fallback tracking beacon used by the frontend share button itself, so
     * we can register the *intent to share* even if the recipient never taps
     * the resulting WhatsApp link.
     */
    @PostMapping(value = "/api/share/click", consumes = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<Map<String, String>> trackClick(@RequestBody ShareClickRequest body,
                                                          HttpServletRequest request) {
        shareTrackingService.track(
                body.entityType(), body.entityId(), body.ref(),
                body.sharerUserId(), request.getHeader("User-Agent"));
        return ResponseEntity.accepted().body(Map.of("status", "ok"));
    }

    public record ShareClickRequest(
            String entityType,
            UUID entityId,
            String ref,
            UUID sharerUserId
    ) {}

    private String buildOgHtml(String title, String description, String image, String redirectUrl) {
        String safeTitle = escapeHtml(title);
        String safeDescription = escapeHtml(description);
        String safeImage = image == null || image.isBlank() ? "" :
                "<meta property=\"og:image\" content=\"" + escapeHtml(image) + "\" />";
        return "<!doctype html><html lang=\"en\"><head>"
                + "<meta charset=\"UTF-8\" />"
                + "<meta name=\"viewport\" content=\"width=device-width, initial-scale=1\" />"
                + "<title>" + safeTitle + "</title>"
                + "<meta name=\"description\" content=\"" + safeDescription + "\" />"
                + "<meta property=\"og:type\" content=\"website\" />"
                + "<meta property=\"og:site_name\" content=\"Gullygram\" />"
                + "<meta property=\"og:title\" content=\"" + safeTitle + "\" />"
                + "<meta property=\"og:description\" content=\"" + safeDescription + "\" />"
                + "<meta property=\"og:url\" content=\"" + escapeHtml(redirectUrl) + "\" />"
                + safeImage
                + "<meta name=\"twitter:card\" content=\"summary_large_image\" />"
                + "<meta http-equiv=\"refresh\" content=\"0; url=" + escapeHtml(redirectUrl) + "\" />"
                + "</head><body>"
                + "<p>Opening Gullygram… <a href=\"" + escapeHtml(redirectUrl) + "\">Tap here if nothing happens.</a></p>"
                + "<script>window.location.replace(" + jsString(redirectUrl) + ");</script>"
                + "</body></html>";
    }

    private static String escapeHtml(String s) {
        if (s == null) return "";
        return s.replace("&", "&amp;")
                .replace("<", "&lt;")
                .replace(">", "&gt;")
                .replace("\"", "&quot;")
                .replace("'", "&#39;");
    }

    private static String jsString(String s) {
        if (s == null) return "\"\"";
        return "\"" + s.replace("\\", "\\\\").replace("\"", "\\\"") + "\"";
    }
}
