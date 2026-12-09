package com.affiliatelink.security.service;

import com.affiliatelink.security.dto.LoginRequestDTO;
import com.affiliatelink.security.dto.LoginResponseDTO;

/**
 * Connexion, renouvellement et déconnexion.
 *
 * <p>Implémentation : {@link com.affiliatelink.security.service.impl.AuthServiceImpl}.</p>
 */
public interface AuthService {

    /**
     * Vérifie e-mail et mot de passe puis émet un access token et un refresh token.
     *
     * @throws org.springframework.security.authentication.BadCredentialsException identifiants faux
     * @throws org.springframework.security.authentication.DisabledException compte non actif
     */
    LoginResponseDTO login(LoginRequestDTO request);

    /**
     * Échange un refresh token contre une nouvelle paire de tokens (rotation).
     *
     * @throws com.affiliatelink.common.exception.security.InvalidRefreshTokenException token invalide
     */
    LoginResponseDTO refresh(String rawRefreshToken);

    /** Révoque la session du refresh token ; idempotent et silencieux. */
    void logout(String rawRefreshToken);
}
