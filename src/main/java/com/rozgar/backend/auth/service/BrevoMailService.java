package com.rozgar.backend.auth.service;


import com.rozgar.backend.common.exception.RozgarException;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestClient;

import java.util.List;
import java.util.Map;

@Slf4j
@Service
public class BrevoMailService {

    private final RestClient restClient;

    @Value("${rozgar.brevo.api-key}")
    private String apiKey;

    @Value("${rozgar.brevo.sender-email}")
    private String senderEmail;

    @Value("${rozgar.brevo.sender-name}")
    private String senderName;

    public BrevoMailService(RestClient.Builder builder){
        this.restClient = builder.baseUrl("https://api.brevo.com/v3").build();
    }

    public void sendOtpEmail(String toEmail, String toName, String otp) {
        Map<String, Object> body = Map.of(
                "sender", Map.of("name", senderName, "email", senderEmail),
                "to", List.of(Map.of("email", toEmail, "name", toName)),
                "subject", "Your Rozgar verification code",
                "htmlContent", buildHtml(toName, otp)
        );
        try {
            restClient.post()
                    .uri("/smtp/email")
                    .header("api-key", apiKey)
                    .header("Content-Type", "application/json")
                    .header("Accept", "application/json")
                    .body(body)
                    .retrieve()
                    .toBodilessEntity();
        } catch (Exception e) {
            log.error("Failed to send OTP email to {}: {}", toEmail, e.getMessage());
            throw new RozgarException(
                    "Could not send verification email right now. Please try again in a moment.",
                    "EMAIL_SEND_FAILED",
                    HttpStatus.SERVICE_UNAVAILABLE
            );
        }
    }

    private String buildHtml(String name, String otp){
        return """
                <div style="font-family: Arial, sans-serif; max-width: 480px; margin: auto;">
                    <h2 style="color:#1e3a5f;">Verify your Rozgar account</h2>
                    <p>Hi %s,</p>
                    <p>Your verification code is:</p>
                    <div style="font-size: 28px; font-weight: bold; letter-spacing: 6px; background:#f4f4f4; padding: 12px 16px; border-radius: 6px; text-align:center;">%s</div>
                    <p style="color:#666; font-size: 13px; margin-top: 16px;">This code expires in 10 minutes. If you didn't request this, you can ignore this email.</p>
                </div>
                """.formatted(name, otp);
    }
}
