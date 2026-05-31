package com.pulseboard.config;

import com.pulseboard.entity.Streak;
import com.pulseboard.entity.User;
import com.pulseboard.repository.StreakRepository;
import com.pulseboard.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.CommandLineRunner;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;

@Slf4j
@Component
@RequiredArgsConstructor
@ConditionalOnProperty(name = "pulseboard.seed.enabled", havingValue = "true", matchIfMissing = true)
public class DatabaseSeeder implements CommandLineRunner {

    private final UserRepository userRepository;
    private final StreakRepository streakRepository;
    private final PasswordEncoder passwordEncoder;

    @Value("${pulseboard.seed.email}")
    private String seedEmail;

    @Value("${pulseboard.seed.password}")
    private String seedPassword;

    @Value("${pulseboard.seed.name}")
    private String seedName;

    @Override
    public void run(String... args) {
        if (userRepository.existsByEmail(seedEmail)) {
            log.info("Seed user '{}' already exists — skipping seed.", seedEmail);
            return;
        }

        User user = User.builder()
                .email(seedEmail)
                .password(passwordEncoder.encode(seedPassword))
                .name(seedName)
                .build();
        user = userRepository.save(user);

        Streak streak = Streak.builder()
                .user(user)
                .currentStreak(0)
                .longestStreak(0)
                .build();
        streakRepository.save(streak);

        log.info("Seeded test user '{}' (id={}).", user.getEmail(), user.getId());
    }
}
