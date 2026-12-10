package com.affiliatelink.affiliate.controller;

import com.affiliatelink.affiliate.service.ClickService;
import jakarta.servlet.http.HttpServletRequest;
import lombok.RequiredArgsConstructor;
import org.springframework.http.CacheControl;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RestController;

import java.net.URI;

/**
 * US2 : le lien d'affiliation cliqué par les visiteurs, par exemple
 * {@code http://localhost:8080/r/3f2b8c1a9d4e4f7a}.
 *
 * <p><b>Route publique</b> : le visiteur n'a pas de compte, donc pas de token
 * ({@code permitAll} dans SecurityConfig). C'est la seule route du module ouverte à tout Internet.</p>
 *
 * <p><b>Pas de @RequestMapping("/api/...")</b> : ce n'est pas une API JSON consommée par un front,
 * c'est une URL courte, partagée par le publisher sur ses réseaux, et ouverte par un navigateur.</p>
 */
@RestController
@RequiredArgsConstructor
public class RedirectController {

    private final ClickService clickService;

    @GetMapping("/r/{code}")
    public ResponseEntity<Void> redirect(@PathVariable String code, HttpServletRequest request) {

        // IP du visiteur : l'adresse de la connexion TCP qui arrive au serveur.
        // Derrière un proxy ou un load balancer, ce serait l'IP du proxy : il faudrait alors
        // lire l'en-tête X-Forwarded-For, mais SEULEMENT s'il est posé par un proxy de confiance
        // (server.forward-headers-strategy), car un client peut l'inventer pour frauder.
        String ipAddress = request.getRemoteAddr();

        URI destination = clickService.registerClick(code, ipAddress);

        // 302 Found + en-tête Location : le navigateur suit la redirection tout seul.
        // - Pas 301 (permanent) : le navigateur le mettrait en cache et les clics suivants
        //   iraient DIRECTEMENT chez la marque, sans passer par nous : ils ne seraient jamais comptés.
        // - Cache-Control: no-store : aucun cache (navigateur, proxy) ne doit garder la réponse,
        //   puisque chaque réponse porte un aff_click_id différent.
        return ResponseEntity.status(HttpStatus.FOUND)
                .location(destination)
                .cacheControl(CacheControl.noStore())
                .build();
    }
}
