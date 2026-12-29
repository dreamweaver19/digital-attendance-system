package com.attendance.service;

import com.attendance.exception.BadRequestException;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;
import java.util.List;
import java.util.Map;

@Service
public class AccountMail {
    private final RestClient client;
    private final String resend;
    private final String brevo;
    private final String sender;

    @Autowired
    public AccountMail(@Value("${RESEND_API_KEY:}") String resend,
                       @Value("${BREVO_API_KEY:}") String brevo,
                       @Value("${MAIL_FROM:}") String sender) {
        this(resend, brevo, sender, buildClient());
    }

    private static RestClient buildClient() {
        var request = new SimpleClientHttpRequestFactory();
        request.setConnectTimeout(5000);
        request.setReadTimeout(10000);
        return RestClient.builder().requestFactory(request).build();
    }

    AccountMail(String resend, String brevo, String sender, RestClient client) {
        this.resend = resend.strip();
        this.brevo = brevo.strip();
        this.sender = sender.strip();
        this.client = client;
    }

    public boolean enabled() {
        if (sender.isBlank()) return false;
        return brevo.isBlank() ? !resend.isBlank() : sender.matches("[^\\s<>@]+@[^\\s<>@]+\\.[^\\s<>@]+");
    }

    public void send(String recipient, String purpose, String code) {
        if (!enabled()) throw new BadRequestException("Email delivery is not configured");
        boolean reset = purpose.equals("reset");
        String action = reset ? "reset your password" : "verify your email";
        String subject = reset ? "AttendIQ password reset" : "Verify your AttendIQ email";
        String text = "Use this one-time code to " + action + " within 15 minutes: " + code
                + ". If you did not request this, ignore this email.";
        try {
            if (!brevo.isBlank()) {
                client.post().uri("https://api.brevo.com/v3/smtp/email")
                        .header("api-key",brevo)
                        .body(Map.of("sender", Map.of("name","AttendIQ","email",sender),
                                "to", List.of(Map.of("email",recipient)),
                                "subject",subject,"textContent",text))
                        .retrieve().toBodilessEntity();
            } else {
                client.post().uri("https://api.resend.com/emails")
                        .headers(h -> h.setBearerAuth(resend))
                        .body(Map.of("from",sender,"to",List.of(recipient),"subject",subject,"text",text))
                        .retrieve().toBodilessEntity();
            }
        } catch (RestClientException ex) {
            // Do not log provider payloads or retry via a second provider.
            throw new DeliveryUnavailable();
        }
    }

    public static final class DeliveryUnavailable extends RuntimeException {}
}
