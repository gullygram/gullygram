package com.gullygram.backend.service;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.stereotype.Service;

@Service
@RequiredArgsConstructor
@Slf4j
public class EmailService {

    private final JavaMailSender mailSender;

    @Value("${spring.mail.username}")
    private String fromEmail;

    @Value("${app.frontend-url}")
    private String frontendUrl;

    public void sendVerificationEmail(String toEmail, String token) {
        String link = frontendUrl + "/verify-email?token=" + token;

        SimpleMailMessage message = new SimpleMailMessage();
        message.setFrom(fromEmail);
        message.setTo(toEmail);
        message.setSubject("Verify your GullyGram email");
        message.setText(
            "Hi,\n\n" +
            "Thanks for signing up for GullyGram!\n\n" +
            "Click the link below to verify your email address:\n" +
            link + "\n\n" +
            "This link expires in 24 hours.\n\n" +
            "If you didn't create a GullyGram account, you can safely ignore this email.\n\n" +
            "— GullyGram Team"
        );

        try {
            mailSender.send(message);
            log.info("Verification email sent to {}", toEmail);
        } catch (Exception e) {
            log.error("Failed to send verification email to {}: {}", toEmail, e.getMessage());
            throw new RuntimeException("Failed to send verification email. Please try again.");
        }
    }

    public void sendOtpEmail(String toEmail, String otpCode) {
        SimpleMailMessage message = new SimpleMailMessage();
        message.setFrom(fromEmail);
        message.setTo(toEmail);
        message.setSubject("Your GullyGram login code");
        message.setText(
            "Hi,\n\n" +
            "Your GullyGram login code is:\n\n" +
            "    " + otpCode + "\n\n" +
            "This code expires in 5 minutes.\n\n" +
            "If you didn't request this, someone may be trying to access your account.\n\n" +
            "— GullyGram Team"
        );

        try {
            mailSender.send(message);
            log.info("OTP email sent to {}", toEmail);
        } catch (Exception e) {
            log.error("Failed to send OTP email to {}: {}", toEmail, e.getMessage());
            throw new RuntimeException("Failed to send OTP email. Please try again.");
        }
    }

    public void sendPasswordResetEmail(String toEmail, String token) {
        String link = frontendUrl + "/reset-password?token=" + token;

        SimpleMailMessage message = new SimpleMailMessage();
        message.setFrom(fromEmail);
        message.setTo(toEmail);
        message.setSubject("Reset your GullyGram password");
        message.setText(
            "Hi,\n\n" +
            "We received a request to reset your GullyGram password.\n\n" +
            "Click the link below to set a new password:\n" +
            link + "\n\n" +
            "This link expires in 15 minutes.\n\n" +
            "If you didn't request a password reset, you can safely ignore this email.\n" +
            "Your password will not be changed.\n\n" +
            "— GullyGram Team"
        );

        try {
            mailSender.send(message);
            log.info("Password reset email sent to {}", toEmail);
        } catch (Exception e) {
            log.error("Failed to send password reset email to {}: {}", toEmail, e.getMessage());
            throw new RuntimeException("Failed to send password reset email. Please try again.");
        }
    }
}
