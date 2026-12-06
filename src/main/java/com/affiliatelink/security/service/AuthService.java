package com.affiliatelink.security.service;

import com.affiliatelink.profile.ProfileAuthenticationApi;
import com.affiliatelink.profile.ProfileCredentials;
import com.affiliatelink.security.dto.LoginRequestDTO;
import com.affiliatelink.security.dto.LoginResponseDTO;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Service;

/**
 * Cas d'usage "se connecter" : vérifie les identifiants puis émet la paire de tokens.
 */
@Service
public class AuthService {

    private static final Logger log = LoggerFactory.getLogger(AuthService.class);
    private static final String TOKEN_TYPE = "Bearer";

    private final AuthenticationManager authenticationManager;
    private final ProfileAuthenticationApi profileAuthenticationApi;
    private final JwtService jwtService;
    private final RefreshTokenService refreshTokenService;

    public AuthService(
            AuthenticationManager authenticationManager,
            ProfileAuthenticationApi profileAuthenticationApi,
            JwtService jwtService,
            RefreshTokenService refreshTokenService
    ) {
        this.authenticationManager = authenticationManager;
        this.profileAuthenticationApi = profileAuthenticationApi;
        this.jwtService = jwtService;
        this.refreshTokenService = refreshTokenService;
    }

    /**
     * @throws org.springframework.security.authentication.BadCredentialsException e-mail inconnu ou mauvais mot de passe (401)
     * @throws org.springframework.security.authentication.DisabledException       bon mot de passe, compte PENDING ou SUSPENDED (403)
     */
    public LoginResponseDTO login(LoginRequestDTO request) {
        // 1. Jeton "non authentifié" : juste les identifiants reçus, à vérifier.
        // 2. ProviderManager -> DaoAuthenticationProvider -> ProfileUserDetailsService + BCrypt
        //    -> lève une AuthenticationException en cas d'échec.
        Authentication authentication = authenticationManager.authenticate(
                UsernamePasswordAuthenticationToken.unauthenticated(request.email(), request.password()));

        // 3. Le principal ne contient que l'e-mail : on relit l'id et le rôle via l'API du module profile.
        ProfileCredentials credentials = profileAuthenticationApi
                .findCredentialsByEmail(authentication.getName())
                .orElseThrow(() -> new IllegalStateException("Authenticated profile no longer exists"));

        // 4. Émission de la paire de tokens.
        String accessToken = jwtService.generateAccessToken(credentials.id(), credentials.role());
        String refreshToken = refreshTokenService.issue(credentials.id());

        log.info("Login succeeded profileId={} role={}", credentials.id(), credentials.role());

        return new LoginResponseDTO(
                accessToken,
                refreshToken,
                TOKEN_TYPE,
                jwtService.accessTokenTtl().toSeconds()
        );
    }
}
