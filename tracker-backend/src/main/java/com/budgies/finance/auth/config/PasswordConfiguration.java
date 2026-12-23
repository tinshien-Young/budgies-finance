package com.budgies.finance.auth.config;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.DelegatingPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.crypto.password.Pbkdf2PasswordEncoder;

import java.util.Map;

@Configuration
public class PasswordConfiguration {

    // PBKDF2 for new hashes: no 72-byte input cap (BCrypt has one), so long
    // passphrases are hashed in full. BCrypt stays registered to verify any
    // hash created before this switch.
    @Bean
    public PasswordEncoder passwordEncoder() {
        Pbkdf2PasswordEncoder pbkdf2 = Pbkdf2PasswordEncoder.defaultsForSpringSecurity_v5_8();
        BCryptPasswordEncoder bcrypt = new BCryptPasswordEncoder();

        DelegatingPasswordEncoder encoder = new DelegatingPasswordEncoder(
                "pbkdf2", Map.of("pbkdf2", pbkdf2, "bcrypt", bcrypt));
        encoder.setDefaultPasswordEncoderForMatches(bcrypt);
        return encoder;
    }
}
