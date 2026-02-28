package com.gullygram.backend.controller;

import com.gullygram.backend.dto.request.FcmTokenRequest;
import com.gullygram.backend.entity.FcmToken;
import com.gullygram.backend.entity.User;
import com.gullygram.backend.repository.FcmTokenRepository;
import com.gullygram.backend.repository.UserRepository;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDateTime;
import java.util.UUID;

@RestController
@RequestMapping("/api/notifications/fcm")
@RequiredArgsConstructor
@Slf4j
public class FcmController {

    private final FcmTokenRepository fcmTokenRepository;
    private final UserRepository userRepository;

    @PostMapping("/token")
    public ResponseEntity<Void> registerToken(@AuthenticationPrincipal UserDetails userDetails,
                                            @Valid @RequestBody FcmTokenRequest request) {
        UUID userId = UUID.fromString(userDetails.getUsername());
        
        fcmTokenRepository.findByToken(request.getToken())
                .ifPresentOrElse(
                    existing -> {
                        existing.setLastUsedAt(LocalDateTime.now());
                        fcmTokenRepository.save(existing);
                    },
                    () -> {
                        User user = userRepository.findById(userId).orElseThrow();
                        FcmToken newToken = FcmToken.builder()
                                .user(user)
                                .token(request.getToken())
                                .deviceType(request.getDeviceType())
                                .build();
                        fcmTokenRepository.save(newToken);
                    }
                );
        
        log.info("Registered/Updated FCM token for user {}", userId);
        return ResponseEntity.ok().build();
    }

    @DeleteMapping("/token")
    public ResponseEntity<Void> unregisterToken(@Valid @RequestBody FcmTokenRequest request) {
        fcmTokenRepository.deleteByToken(request.getToken());
        log.info("Unregistered FCM token");
        return ResponseEntity.ok().build();
    }
}
