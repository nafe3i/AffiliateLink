package com.affiliatelink.security.service;

import com.affiliatelink.profile.ProfileAuthenticationApi;
import com.affiliatelink.profile.ProfileCredentials;
import org.springframework.security.core.userdetails.User;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.stereotype.Service;

/**
 * Pont entre le module profile et Spring Security : charge un utilisateur par e-mail.
 * Appelé par DaoAuthenticationProvider pendant le login.
 * Ne vérifie NI le mot de passe NI le statut : c'est le rôle du provider.
 */
@Service
public class ProfileUserDetailsService implements UserDetailsService {

    private final ProfileAuthenticationApi profileAuthenticationApi;

    public ProfileUserDetailsService(ProfileAuthenticationApi profileAuthenticationApi) {
        this.profileAuthenticationApi = profileAuthenticationApi;
    }

    @Override
    public UserDetails loadUserByUsername(String email) {
        ProfileCredentials credentials = profileAuthenticationApi.findCredentialsByEmail(email)
                // Message sans l'e-mail (loi 09-08). Le provider remplace de toute façon
                // cette exception par BadCredentialsException (hideUserNotFoundExceptions = true).
                .orElseThrow(() -> new UsernameNotFoundException("Profile not found"));

        return User.withUsername(credentials.email())
                .password(credentials.passwordHash())
                // roles("ADMIN") ajoute le préfixe : authority = "ROLE_ADMIN"
                .roles(credentials.role().name())
                // Compte PENDING ou SUSPENDED -> isEnabled() = false
                .disabled(!credentials.active())
                .build();
    }
}
