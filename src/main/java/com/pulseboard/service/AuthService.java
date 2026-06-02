package com.pulseboard.service;

import com.pulseboard.dto.AuthResponse;
import com.pulseboard.dto.LoginRequest;
import com.pulseboard.dto.RegisterRequest;
import com.pulseboard.entity.Streak;
import com.pulseboard.entity.User;
import com.pulseboard.repository.StreakRepository;
import com.pulseboard.repository.UserRepository;
import com.pulseboard.security.JwtService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import static org.springframework.http.HttpStatus.CONFLICT;
import static org.springframework.http.HttpStatus.UNAUTHORIZED;

@Slf4j
@Service
@RequiredArgsConstructor
public class AuthService {

    private final UserRepository userRepository;
    private final StreakRepository streakRepository;
    private final PasswordEncoder passwordEncoder;
    private final JwtService jwtService;

    @Transactional
    public AuthResponse register(RegisterRequest request) {
        if (userRepository.existsByEmail(request.email())) {
            log.warn("Registration rejected — email already exists: {}", request.email());
            throw new ResponseStatusException(CONFLICT, "Email already registered");
        }

        User user = userRepository.save(User.builder()
                .email(request.email())
                .password(passwordEncoder.encode(request.password()))
                .name(request.name())
                .build());

        streakRepository.save(Streak.builder()
                .user(user)
                .currentStreak(0)
                .longestStreak(0)
                .build());

        log.info("User registered: userId={} email={}", user.getId(), user.getEmail());
        return toResponse(user);
    }

    @Transactional(readOnly = true)
    public AuthResponse login(LoginRequest request) {
        User user = userRepository.findByEmail(request.email())
                .orElseThrow(() -> {
                    log.warn("Login failed — unknown email: {}", request.email());
                    return new ResponseStatusException(UNAUTHORIZED, "Invalid credentials");
                });

        if (!passwordEncoder.matches(request.password(), user.getPassword())) {
            log.warn("Login failed — bad password for userId={} email={}", user.getId(), user.getEmail());
            throw new ResponseStatusException(UNAUTHORIZED, "Invalid credentials");
        }

        log.info("User logged in: userId={} email={}", user.getId(), user.getEmail());
        return toResponse(user);
    }

    private AuthResponse toResponse(User user) {
        String token = jwtService.generateToken(user);
        return AuthResponse.bearer(
                token,
                jwtService.getExpirationMs(),
                user.getId(),
                user.getEmail(),
                user.getName()
        );
    }
}
