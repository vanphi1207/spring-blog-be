package me.ihqqq.spring_blog.config;

import lombok.AccessLevel;
import lombok.RequiredArgsConstructor;
import lombok.experimental.FieldDefaults;
import lombok.extern.slf4j.Slf4j;
import me.ihqqq.spring_blog.constant.PredefinedRole;
import me.ihqqq.spring_blog.entity.Role;
import me.ihqqq.spring_blog.entity.User;
import me.ihqqq.spring_blog.repository.RoleRepository;
import me.ihqqq.spring_blog.repository.UserRepository;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationRunner;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.util.HashSet;
import java.util.Set;

@Configuration
@RequiredArgsConstructor
@FieldDefaults(level = AccessLevel.PRIVATE, makeFinal = true)
@Slf4j
public class ApplicationInitConfig {

    static final int MIN_ADMIN_PASSWORD_LENGTH = 12;
    static final Set<String> FORBIDDEN_WORDS = Set.of("admin", "password", "123456", "qwerty");

    PasswordEncoder passwordEncoder;

    @Bean
    @ConditionalOnProperty(
            prefix = "spring",
            value = "datasource.driverClassName",
            havingValue = "com.mysql.cj.jdbc.Driver")
    ApplicationRunner applicationRunner(
            UserRepository userRepository,
            RoleRepository roleRepository,
            @Value("${app.admin.username}") String adminUsername,
            @Value("${app.admin.email}") String adminEmail,
            @Value("${app.admin.password}") String adminPassword) {

        return args -> {
            if (userRepository.findByUsername(adminUsername).isEmpty()) {
                validateAdminPassword(adminPassword);

                roleRepository.save(Role.builder()
                        .name(PredefinedRole.USER_ROLE)
                        .description("User role")
                        .build());

                Role adminRole = roleRepository.save(Role.builder()
                        .name(PredefinedRole.ADMIN_ROLE)
                        .description("Admin role")
                        .build());

                var roles = new HashSet<Role>();
                roles.add(adminRole);

                User user = User.builder()
                        .username(adminUsername)
                        .password(passwordEncoder.encode(adminPassword))
                        .email(adminEmail)
                        .emailVerified(true)
                        .roles(roles)
                        .build();

                userRepository.save(user);
                log.info("Admin user '{}' has been created", adminUsername);
            }
            log.info("Application initialization completed....");
        };
    }

    private void validateAdminPassword(String password) {
        if (password == null || password.isBlank()) {
            throw new IllegalStateException(
                    "Chưa có tài khoản admin trong DB. Hãy đặt biến môi trường ADMIN_PASSWORD "
                            + "(tối thiểu " + MIN_ADMIN_PASSWORD_LENGTH + " ký tự) để tạo admin lần đầu.");
        }

        String lower = password.toLowerCase();
        boolean tooShort = password.length() < MIN_ADMIN_PASSWORD_LENGTH;
        boolean forbidden = FORBIDDEN_WORDS.stream().anyMatch(lower::contains);

        if (tooShort || forbidden) {
            throw new IllegalStateException(
                    "ADMIN_PASSWORD quá yếu: cần tối thiểu " + MIN_ADMIN_PASSWORD_LENGTH
                            + " ký tự và không chứa các từ dễ đoán như admin, password, 123456, qwerty.");
        }
    }
}