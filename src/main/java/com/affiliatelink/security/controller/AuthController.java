package com.affiliatelink.security.controller;

import com.affiliatelink.security.dto.LoginRequestDTO;
import com.affiliatelink.security.dto.LoginResponseDTO;
import com.affiliatelink.security.dto.RefreshTokenRequestDTO;
import com.affiliatelink.security.service.AuthService;
import jakarta.validation.Valid;
import org.springframework.http.CacheControl;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/auth")
public class AuthController {

    private final AuthService authService;

    public AuthController(AuthService authService) {
        this.authService = authService;
    }

    @PostMapping("/login")
    public ResponseEntity<LoginResponseDTO> login(@Valid @RequestBody LoginRequestDTO request) {
        return tokens(authService.login(request));
    }

    /** Renouvellement : POST (non sûr, non idempotent) car il révoque l'ancien token et en crée un. */
    @PostMapping("/refresh")
    public ResponseEntity<LoginResponseDTO> refresh(@Valid @RequestBody RefreshTokenRequestDTO request) {
        return tokens(authService.refresh(request.refreshToken()));
    }

    /**
     * Déconnexion : 204 dans tous les cas (token inconnu, déjà révoqué...), pour ne rien
     * révéler et rester idempotent. Publique : elle doit marcher même si l'access token a expiré.
     */
    @PostMapping("/logout")
    public ResponseEntity<Void> logout(@Valid @RequestBody RefreshTokenRequestDTO request) {
        authService.logout(request.refreshToken());
        return ResponseEntity.noContent().build();
    }

    private static ResponseEntity<LoginResponseDTO> tokens(LoginResponseDTO body) {
        return ResponseEntity.ok()
                // Une réponse contenant des tokens ne doit être gardée par aucun cache (RFC 6749 §5.1).
                .cacheControl(CacheControl.noStore())
                .body(body);
    }
}
