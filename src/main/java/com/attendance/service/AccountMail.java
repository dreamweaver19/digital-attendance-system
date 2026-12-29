package com.attendance.service;

import com.attendance.exception.BadRequestException;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestClient;
import java.util.Map;

@Service
public class AccountMail {
    private final String key;
    private final String sender;
    public AccountMail(@Value("${RESEND_API_KEY:}") String key, @Value("${MAIL_FROM:}") String sender) {
        this.key = key;
        this.sender = sender;
    }
    public boolean enabled() { return !key.isBlank() && !sender.isBlank(); }
    public void send(String recipient, String purpose, String code) {
        if (!enabled()) throw new BadRequestException("Email delivery is not configured");
        String action = purpose.equals("reset") ? "reset your password" : "verify your email";
        RestClient.create().post().uri("https://api.resend.com/emails")
            .headers(h -> h.setBearerAuth(key))
            .body(Map.of("from", sender, "to", java.util.List.of(recipient),
                "subject", "AttendIQ account confirmation",
                "text", "Use this one-time code to " + action + " within 15 minutes: " + code
                    + ". If you did not request this, ignore this email."))
            .retrieve().toBodilessEntity();
    }
}
