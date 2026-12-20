package me.ihqqq.spring_blog.config;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;

/**
 * Tách bean PasswordEncoder ra khỏi SecurityConfig để tránh vòng phụ thuộc:
 * SecurityConfig -> CustomJwtDecoder -> AuthenticationService -> PasswordEncoder
 */
@Configuration
public class PasswordEncoderConfig {

    @Bean
    PasswordEncoder passwordEncoder() {
        return new BCryptPasswordEncoder(10);
    }
}