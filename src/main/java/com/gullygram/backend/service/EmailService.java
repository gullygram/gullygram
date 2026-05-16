package com.gullygram.backend.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Service;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.Map;

@Service
@Slf4j
public class EmailService {

    private static final String RESEND_ENDPOINT = "https://api.resend.com/emails";
    private static final ObjectMapper MAPPER = new ObjectMapper();

    @Value("${RESEND_API_KEY:}")
    private String resendApiKey;

    @Value("${RESEND_FROM:onboarding@resend.dev}")
    private String fromEmail;

    @Value("${app.frontend-url}")
    private String frontendUrl;

    private final HttpClient httpClient = HttpClient.newBuilder()
        .connectTimeout(Duration.ofSeconds(10))
        .build();

    @Async
    public void sendVerificationEmail(String toEmail, String token) {
        String link = frontendUrl + "/verify-email?token=" + token;
        sendEmail(
            toEmail,
            "Verify your GullyGram email",
            "Hi,\n\n" +
            "Thanks for signing up for GullyGram!\n\n" +
            "Click the link below to verify your email address:\n" +
            link + "\n\n" +
            "This link expires in 24 hours.\n\n" +
            "If you didn't create a GullyGram account, you can safely ignore this email.\n\n" +
            "— GullyGram Team"
        );
    }

    @Async
    public void sendOtpEmail(String toEmail, String otpCode) {
        sendEmail(
            toEmail,
            "Your GullyGram login code",
            "Hi,\n\n" +
            "Your GullyGram login code is:\n\n" +
            "    " + otpCode + "\n\n" +
            "This code expires in 5 minutes.\n\n" +
            "If you didn't request this, someone may be trying to access your account.\n\n" +
            "— GullyGram Team"
        );
    }

    @Async
    public void sendPasswordResetEmail(String toEmail, String token) {
        String link = frontendUrl + "/reset-password?token=" + token;
        sendEmail(
            toEmail,
            "Reset your GullyGram password",
            "Hi,\n\n" +
            "We received a request to reset your GullyGram password.\n\n" +
            "Click the link below to set a new password:\n" +
            link + "\n\n" +
            "This link expires in 15 minutes.\n\n" +
            "If you didn't request a password reset, you can safely ignore this email.\n" +
            "Your password will not be changed.\n\n" +
            "— GullyGram Team"
        );
    }

    private void sendEmail(String toEmail, String subject, String text) {
        if (resendApiKey == null || resendApiKey.isBlank()) {
            log.error("RESEND_API_KEY is not configured; cannot send email to {}", toEmail);
            return;
        }
        try {
            String body = MAPPER.writeValueAsString(Map.of(
                "from", fromEmail,
                "to", toEmail,
                "subject", subject,
                "text", text
            ));
            HttpRequest request = HttpRequest.newBuilder()
                .uri(URI.create(RESEND_ENDPOINT))
                .header("Authorization", "Bearer " + resendApiKey)
                .header("Content-Type", "application/json")
                .timeout(Duration.ofSeconds(15))
                .POST(HttpRequest.BodyPublishers.ofString(body))
                .build();

            HttpResponse<String> response = httpClient.send(request, HttpResponse.BodyHandlers.ofString());

            if (response.statusCode() >= 200 && response.statusCode() < 300) {
                log.info("Email sent to {} via Resend (subject: {})", toEmail, subject);
            } else {
                log.error("Resend returned {} when sending to {}: {}", response.statusCode(), toEmail, response.body());
            }
        } catch (Exception e) {
            log.error("Failed to send email to {}: {}", toEmail, e.getMessage());
        }
    }
}
