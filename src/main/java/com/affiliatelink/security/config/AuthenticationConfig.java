package com.affiliatelink.security.config;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.authentication.AccountStatusUserDetailsChecker;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.ProviderManager;
import org.springframework.security.authentication.dao.DaoAuthenticationProvider;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.crypto.password.PasswordEncoder;

/**
 * Configuration de l'authentification par e-mail + mot de passe (login).
 *
 * Ordre par défaut de DaoAuthenticationProvider :
 *   loadUserByUsername -> statut (pre-checks) -> mot de passe -> post-checks.
 * On l'inverse : le statut n'est vérifié qu'APRÈS le mot de passe, pour ne pas révéler
 * à un inconnu qu'un compte existe et qu'il est PENDING ou SUSPENDED.
 *   - mot de passe faux / e-mail inconnu -> BadCredentialsException (401 générique)
 *   - bon mot de passe, compte inactif   -> DisabledException (403 ACCOUNT_NOT_ACTIVE)
 */
@Configuration
public class   AuthenticationConfig {

    @Bean
    public AuthenticationManager authenticationManager(
            UserDetailsService userDetailsService,
            PasswordEncoder passwordEncoder
    ) {
        DaoAuthenticationProvider provider = new DaoAuthenticationProvider(userDetailsService);
        provider.setPasswordEncoder(passwordEncoder);
        // Aucun contrôle de statut avant le mot de passe...
        provider.setPreAuthenticationChecks(user -> { });
        // ...tous les contrôles de statut (désactivé, verrouillé, expiré) après.
        provider.setPostAuthenticationChecks(new AccountStatusUserDetailsChecker());
        // ProviderManager : l'implémentation standard d'AuthenticationManager,
        // qui délègue à une liste de providers (ici un seul).
        return new ProviderManager(provider);

    }
}
