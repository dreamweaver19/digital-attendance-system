package com.attendance.controller;

import com.attendance.exception.BadRequestException;
import com.attendance.repository.UserRepository;
import com.attendance.service.AccountMail;
import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;

import java.security.SecureRandom;
import java.util.HexFormat;
import java.util.Locale;
import java.util.Map;

@RestController
@RequestMapping("/api/auth/codes")
public class AccountCodeController {
    private final AccountMail mail;
    private final UserRepository users;
    private final JdbcTemplate db;
    private final PasswordEncoder encoder;
    private final SecureRandom random = new SecureRandom();

    public AccountCodeController(AccountMail mail, UserRepository users, JdbcTemplate db, PasswordEncoder encoder) {
        this.mail = mail;
        this.users = users;
        this.db = db;
        this.encoder = encoder;
    }

    public record Input(@Email @NotBlank String email, @NotNull @Pattern(regexp="verify|reset") String purpose,
                        @Size(max=64) String code, @Size(min=8,max=72) String password) {}

    @GetMapping("/enabled")
    public Map<String,Boolean> enabled() { return Map.of("enabled", mail.enabled()); }

    private String digest(String code) {
        try {
            return HexFormat.of().formatHex(java.security.MessageDigest.getInstance("SHA-256")
                    .digest(code.getBytes(java.nio.charset.StandardCharsets.UTF_8)));
        } catch (java.security.NoSuchAlgorithmException e) { throw new IllegalStateException(e); }
    }

    @PostMapping("/request")
    @Transactional
    public Map<String,String> request(@Valid @RequestBody Input input) {
        if (!mail.enabled()) throw new BadRequestException("Email delivery is not configured");
        var response = Map.of("message","If eligible, check your inbox for a code.");
        var user = users.findByEmail(input.email().trim().toLowerCase(Locale.ROOT)).orElse(null);
        if (user == null || !user.isEnabled()) return response;
        db.queryForObject("select id from users where id=? for update", Long.class, user.getId());
        long now = System.currentTimeMillis();
        if (db.queryForObject("select count(*) from account_codes where user_id=? and purpose=? and expires_at>?",
                Long.class,user.getId(),input.purpose(),now+840000) > 0) return response;
        db.update("delete from account_codes where user_id=? and purpose=?",user.getId(),input.purpose());
        byte[] bytes = new byte[18];
        random.nextBytes(bytes);
        String code = HexFormat.of().formatHex(bytes);
        db.update("insert into account_codes(user_id,purpose,digest,expires_at) values(?,?,?,?)",
                user.getId(),input.purpose(),digest(code),now+900000);
        mail.send(user.getEmail(),input.purpose(),code);
        return response;
    }

    @PostMapping("/confirm")
    @Transactional
    public Map<String,String> confirm(@Valid @RequestBody Input input) {
        var invalid = new BadRequestException("Invalid or expired code");
        if (input.code()==null || !mail.enabled()) throw invalid;
        var user = users.findByEmail(input.email().trim().toLowerCase(Locale.ROOT)).orElseThrow(() -> invalid);
        if (!user.isEnabled() || db.update("""
            delete from account_codes where user_id=? and purpose=? and digest=? and expires_at>?
            """,user.getId(),input.purpose(),digest(input.code()),System.currentTimeMillis()) != 1) throw invalid;
        if ("reset".equals(input.purpose())) {
            if (input.password()==null || input.password().isBlank()) throw invalid;
            user.setPassword(encoder.encode(input.password()));
            user.revokeSessions();
        }
        user.verifyEmail();
        return Map.of("message","Account updated. Please sign in.");
    }
}
