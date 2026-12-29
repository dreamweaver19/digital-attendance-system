package com.attendance.service;

import com.attendance.dto.AuthRequest;
import com.attendance.dto.AuthResponse;
import com.attendance.dto.ChangePasswordRequest;
import com.attendance.dto.UserResponse;
import com.attendance.exception.BadRequestException;
import com.attendance.exception.NotFoundException;
import com.attendance.model.Role;
import com.attendance.model.User;
import com.attendance.repository.UserRepository;
import com.attendance.security.JwtUtil;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Locale;

@Service
public class AuthService {

    private static final Logger log = LoggerFactory.getLogger(AuthService.class);

    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;
    private final JwtUtil jwtUtil;

    public AuthService(UserRepository userRepository, PasswordEncoder passwordEncoder, JwtUtil jwtUtil) {
        this.userRepository = userRepository;
        this.passwordEncoder = passwordEncoder;
        this.jwtUtil = jwtUtil;
    }

    @Transactional
    public AuthResponse register(AuthRequest request) {
        String email = normalizeEmail(request.getEmail());
        if (userRepository.existsByEmail(email)) {
            throw new BadRequestException("An account with this email already exists");
        }
        if (request.getRole() != null && !request.getRole().isBlank()
                && !"STUDENT".equalsIgnoreCase(request.getRole().trim())) {
            throw new BadRequestException("Public registration is for students only");
        }
        Role role = Role.STUDENT;

        User user = new User();
        user.setEmail(email);
        String name = request.getName() == null || request.getName().isBlank()
                ? email.split("@")[0] : request.getName().trim();
        user.setName(name.length() < 2 ? "Student" : name);
        user.setPassword(passwordEncoder.encode(request.getPassword()));
        user.setRole(role);
        user.setEnabled(true);

        User saved = userRepository.save(user);
        log.info("Registered user id={} role={}", saved.getId(), role);
        return toAuthResponse(saved, jwtUtil.generateToken(saved.getEmail(), saved.getRole().name(), saved.getSessionVersion()));
    }

    @Transactional(readOnly = true)
    public AuthResponse login(AuthRequest request) {
        String email = normalizeEmail(request.getEmail());
        User user = userRepository.findByEmail(email)
                .orElseThrow(() -> new BadCredentialsException("Invalid email or password"));

        if (!user.isEnabled()) {
            throw new BadCredentialsException("Account is disabled");
        }
        if (!passwordEncoder.matches(request.getPassword(), user.getPassword())) {
            throw new BadCredentialsException("Invalid email or password");
        }
        log.info("User logged in id={}", user.getId());
        return toAuthResponse(user, jwtUtil.generateToken(user.getEmail(), user.getRole().name(), user.getSessionVersion()));
    }

    @Transactional(readOnly = true)
    public UserResponse getMe() {
        String email = SecurityContextHolder.getContext().getAuthentication().getName();
        User user = userRepository.findByEmail(email)
                .orElseThrow(() -> new NotFoundException("User not found"));
        return toUserResponse(user);
    }

    @Transactional
    public void changePassword(ChangePasswordRequest request) {
        String email = SecurityContextHolder.getContext().getAuthentication().getName();
        User user = userRepository.findByEmail(email)
                .orElseThrow(() -> new NotFoundException("User not found"));
        if (!passwordEncoder.matches(request.getCurrentPassword(), user.getPassword())) {
            throw new BadRequestException("Current password is incorrect");
        }
        userRepository.clearCodes(user.getId());
        user.revokeSessions();
        user.setPassword(passwordEncoder.encode(request.getNewPassword()));
        userRepository.save(user);
        log.info("Password changed for user id={}", user.getId());
    }

    @Transactional(readOnly = true)
    public List<UserResponse> getAllUsers() {
        return userRepository.findAll().stream().map(this::toUserResponse).toList();
    }

    @Transactional
    public void toggleUserEnabled(Long userId) {
        // Serialize administrator changes so two admins cannot disable each other concurrently.
        var admins = userRepository.lockAdmins();
        User user = userRepository.findById(userId)
                .orElseThrow(() -> new NotFoundException("User not found"));
        if (user.getEmail().equalsIgnoreCase(SecurityContextHolder.getContext().getAuthentication().getName())
                || (user.isEnabled() && user.getRole() == Role.ADMIN && admins.size() <= 1)) {
            throw new BadRequestException("Cannot disable your own account or the last administrator");
        }
        userRepository.clearCodes(user.getId());
        user.revokeSessions();
        user.setEnabled(!user.isEnabled());
        userRepository.save(user);
    }

    private String normalizeEmail(String email) {
        return email.trim().toLowerCase(Locale.ROOT);
    }

    private AuthResponse toAuthResponse(User user, String token) {
        return new AuthResponse(token, user.getId(), user.getName(), user.getEmail(), user.getRole().name());
    }

    private UserResponse toUserResponse(User user) {
        UserResponse r = new UserResponse();
        r.setId(user.getId());
        r.setName(user.getName());
        r.setEmail(user.getEmail());
        r.setRole(user.getRole().name());
        r.setEnabled(user.isEnabled());
        r.setEmailVerified(user.isEmailVerified());
        r.setCreatedAt(user.getCreatedAt());
        return r;
    }
}
