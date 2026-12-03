package com.affiliatelink.profile.config;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;

/**
 * Le module profile crée les comptes : il possède donc l'outil de hachage des mots de passe.
 * Le module security le recevra par injection pour vérifier les mots de passe au login,
 * ce qui garde une seule direction de dépendance : security -> profile.
 */
@Configuration
public class PasswordEncoderConfig {

    @Bean
    public PasswordEncoder passwordEncoder() {
        return new BCryptPasswordEncoder();
    }
}
