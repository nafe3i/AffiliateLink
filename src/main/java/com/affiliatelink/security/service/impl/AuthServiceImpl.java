package com.affiliatelink.security.service.impl;

import com.affiliatelink.security.service.AuthService;
import com.affiliatelink.security.service.JwtService;
import com.affiliatelink.security.service.RefreshTokenService;
import com.affiliatelink.common.exception.security.InvalidRefreshTokenException;
import com.affiliatelink.profile.ProfileAuthenticationApi;
import com.affiliatelink.profile.ProfileCredentials;
import com.affiliatelink.security.dto.LoginRequestDTO;
import com.affiliatelink.security.dto.LoginResponseDTO;
import com.affiliatelink.security.service.RefreshTokenService.ConsumedRefreshToken;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.authentication.DisabledException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.AuthenticationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Cas d'usage d'authentification : se connecter et renouveler ses tokens.
 */
@Service
public class AuthServiceImpl implements AuthService {

    private static final Logger log = LoggerFactory.getLogger(AuthServiceImpl.class);
    private static final String TOKEN_TYPE = "Bearer";

    private final AuthenticationManager authenticationManager;
    private final ProfileAuthenticationApi profileAuthenticationApi;
    private final JwtService jwtService;
    private final RefreshTokenService refreshTokenService;

    public AuthServiceImpl(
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
     * @throws DisabledException bon mot de passe, compte PENDING ou SUSPENDED (403)
     */
    @Override
    public LoginResponseDTO login(LoginRequestDTO request) {
        // 1. Jeton "non authentifié" : juste les identifiants reçus, à vérifier.
        // 2. ProviderManager -> DaoAuthenticationProvider -> ProfileUserDetailsService + BCrypt
        //    -> lève une AuthenticationException en cas d'échec.
        Authentication authentication;
        try {
            authentication = authenticationManager.authenticate(
                    UsernamePasswordAuthenticationToken.unauthenticated(request.email(), request.password()));
        } catch (AuthenticationException e) {
            // Brief 3 (OWASP A09) : un échec de connexion doit laisser une trace.
            // L'e-mail n'est PAS écrit (donnée personnelle, loi 09-08) : seulement la raison.
            // INFO et non WARN : un mot de passe mal tapé est normal ; une attaque par force brute
            // se voit par le NOMBRE d'échecs, ce sera le rôle d'une métrique, pas d'une ligne de log.
            log.info("Login failed reason={}", loginFailureReason(e));
            throw e;   // relancée : le handler répond toujours 401 ou 403, comme avant
        }

        // 3. Le principal ne contient que l'e-mail : on relit l'id et le rôle via l'API du module profile.
        ProfileCredentials credentials = profileAuthenticationApi
                .findCredentialsByEmail(authentication.getName())
                .orElseThrow(() -> new IllegalStateException("Authenticated profile no longer exists"));

        // 4. Émission de la paire de tokens : nouvelle session (nouvelle famille de refresh tokens).
        String accessToken = jwtService.generateAccessToken(credentials.id(), credentials.role());
        String refreshToken = refreshTokenService.issue(credentials.id());

        log.info("Login succeeded profileId={} role={}", credentials.id(), credentials.role());
        return response(accessToken, refreshToken);
    }

    /**
     * Renouvelle la paire de tokens à partir d'un refresh token (rotation : l'ancien est révoqué).
     *
     * <p>Une seule transaction : consommer l'ancien token et enregistrer le nouveau réussissent
     * ou échouent ensemble. {@code noRollbackFor} : les révocations faites avant un refus
     * (réutilisation, compte inactif) doivent rester enregistrées.</p>
     *
     * @throws InvalidRefreshTokenException token inconnu, expiré, révoqué ou réutilisé (401)
     * @throws DisabledException            le compte n'est plus actif, ex. suspendu entre-temps (403)
     */
    @Override
    @Transactional(noRollbackFor = {InvalidRefreshTokenException.class, DisabledException.class})
    public LoginResponseDTO refresh(String rawRefreshToken) {
        // 1. Valide et révoque l'ancien token (usage unique).
        ConsumedRefreshToken consumed = refreshTokenService.consume(rawRefreshToken);

        // 2. Le compte peut avoir changé depuis le login : on relit son état actuel.
        ProfileCredentials credentials = profileAuthenticationApi.findCredentialsById(consumed.profileId())
                .orElseThrow(InvalidRefreshTokenException::new);
        if (!credentials.active()) {
            // Compte suspendu : on coupe la session, pas seulement ce token.
            refreshTokenService.revokeFamily(consumed.familyId());
            throw new DisabledException("Account is not active");
        }

        // 3. Nouvelle paire, dans la même session ; le rôle est relu (il fait foi, pas l'ancien token).
        String accessToken = jwtService.generateAccessToken(credentials.id(), credentials.role());
        String refreshToken = refreshTokenService.issue(credentials.id(), consumed.familyId());

        log.info("Tokens refreshed profileId={}", credentials.id());
        return response(accessToken, refreshToken);
    }

    /**
     * Déconnexion : le refresh token de cette session ne permet plus aucun renouvellement.
     *
     * <p>Limite assumée du JWT stateless : l'access token déjà émis reste valable jusqu'à son
     * expiration (15 min au plus). Le client doit le supprimer de son côté.</p>
     */
    @Override
    public void logout(String rawRefreshToken) {
        refreshTokenService.revokeSessionOf(rawRefreshToken);
    }

    private LoginResponseDTO response(String accessToken, String refreshToken) {
        return new LoginResponseDTO(accessToken, refreshToken, TOKEN_TYPE, jwtService.accessTokenTtl().toSeconds());
    }

    // Liste fermée de raisons : lisible dans les logs, et réutilisable plus tard comme tag de métrique.
    private static String loginFailureReason(AuthenticationException e) {
        if (e instanceof BadCredentialsException) {
            return "BAD_CREDENTIALS";   // e-mail inconnu OU mauvais mot de passe (volontairement indistincts)
        }
        if (e instanceof DisabledException) {
            return "ACCOUNT_DISABLED";  // bon mot de passe, compte PENDING ou SUSPENDED
        }
        return "OTHER";
    }
}
