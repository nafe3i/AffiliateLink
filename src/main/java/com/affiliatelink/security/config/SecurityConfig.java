package com.affiliatelink.security.config;

import com.affiliatelink.profile.ProfileRole;
import com.affiliatelink.security.service.JwtService;
import com.affiliatelink.security.web.JwtAuthenticationFilter;
import com.affiliatelink.security.web.ProblemDetailAccessDeniedHandler;
import com.affiliatelink.security.web.ProblemDetailAuthenticationEntryPoint;
import com.affiliatelink.security.web.SelfOrAdminAuthorizationManager;
import jakarta.servlet.DispatcherType;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter;
import org.springframework.web.servlet.HandlerExceptionResolver;

/**
 * Chaîne de filtres Spring Security de l'API (stateless, authentification par JWT).
 */
@Configuration
@EnableWebSecurity
public class SecurityConfig {

    // Noms des rôles sans le préfixe "ROLE_" : hasRole/hasAnyRole l'ajoutent eux-mêmes.
    private static final String ADMIN = ProfileRole.ADMIN.name();
    private static final String ADVERTISER = ProfileRole.ADVERTISER.name();
    private static final String PUBLISHER = ProfileRole.PUBLISHER.name();

    @Bean
    public SecurityFilterChain securityFilterChain(
            HttpSecurity http,
            JwtService jwtService,
            // Le résolveur d'exceptions de Spring MVC : il appelle GlobalExceptionHandler.
            @Qualifier("handlerExceptionResolver") HandlerExceptionResolver handlerExceptionResolver
    ) {
        return http
                // API sans cookie de session : le token voyage dans un en-tête, pas de risque CSRF.
                .csrf(AbstractHttpConfigurer::disable)
                .sessionManagement(session ->
                        session.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                .httpBasic(AbstractHttpConfigurer::disable)
                .formLogin(AbstractHttpConfigurer::disable)
                .logout(AbstractHttpConfigurer::disable)

                // Le filtre JWT s'exécute avant le filtre standard de login par formulaire,
                // donc avant l'AuthorizationFilter (dernier de la chaîne) qui lit l'identité.
                .addFilterBefore(new JwtAuthenticationFilter(jwtService),
                        UsernamePasswordAuthenticationFilter.class)

                // Refus de l'ExceptionTranslationFilter : 401 (anonyme) ou 403 (identité connue),
                // au même format ProblemDetail que le reste de l'API.
                .exceptionHandling(exceptions -> exceptions
                        .authenticationEntryPoint(new ProblemDetailAuthenticationEntryPoint(handlerExceptionResolver))
                        .accessDeniedHandler(new ProblemDetailAccessDeniedHandler(handlerExceptionResolver)))

                // Règles évaluées dans l'ordre : la première qui correspond s'applique.
                .authorizeHttpRequests(auth -> auth
                        // Les erreurs déjà traitées (dispatch ERROR) ne sont pas re-filtrées.
                        .dispatcherTypeMatchers(DispatcherType.ERROR).permitAll()
                        // Inscription et connexion : forcément sans token.
                        .requestMatchers(HttpMethod.POST, "/api/advertisers", "/api/publishers").permitAll()
                        // Le renouvellement se fait justement quand l'access token a expiré :
                        // c'est le refresh token (dans le corps) qui prouve l'identité.
                        .requestMatchers(HttpMethod.POST, "/api/auth/login", "/api/auth/refresh").permitAll()
                        // La déconnexion doit marcher même avec un access token expiré : c'est le
                        // refresh token (dans le corps) qui désigne la session à révoquer.
                        .requestMatchers(HttpMethod.POST, "/api/auth/logout").permitAll()
                        // Lien d'affiliation (US2) : ouvert par des visiteurs sans compte -> public.
                        // Seul GET, et seulement /r/{code} : le reste du module reste protégé.
                        .requestMatchers(HttpMethod.GET, "/r/*").permitAll()

                        // --- Autorisation par rôle (US6) ---
                        // hasRole("ADMIN") vérifie l'autorité "ROLE_ADMIN" posée par le filtre JWT.
                        // Modération des comptes.
                        .requestMatchers("/api/admin/**").hasRole(ADMIN)
                        // Annuaires complets : données personnelles de tous les inscrits.
                        .requestMatchers(HttpMethod.GET, "/api/advertisers", "/api/publishers").hasRole(ADMIN)
                        // Une fiche : l'admin, ou le profil lui-même ({id} = son propre id).
                        .requestMatchers(HttpMethod.GET, "/api/advertisers/{id}", "/api/publishers/{id}")
                        .access(new SelfOrAdminAuthorizationManager("id"))
                        // Gestion des offres et campagnes : réservée aux annonceurs.
                        // (Quelle offre ? -> contrôle de propriété dans le service, US7.)
                        .requestMatchers(HttpMethod.POST, "/api/offres", "/api/offres/*/campaigns").hasRole(ADVERTISER)
                        .requestMatchers(HttpMethod.PUT, "/api/offres/*").hasRole(ADVERTISER)
                        .requestMatchers(HttpMethod.PATCH, "/api/campaigns/*/status").hasRole(ADVERTISER)
                        // Liste des campagnes : supervision (admin) ou suivi de ses campagnes (advertiser).
                        .requestMatchers(HttpMethod.GET, "/api/campaigns").hasAnyRole(ADMIN, ADVERTISER)
                        // Catalogue des offres : tout utilisateur connecté (les publishers le parcourent).
                        .requestMatchers(HttpMethod.GET, "/api/offres", "/api/offres/*").authenticated()

                        // --- Participations (US1) ---
                        // Rejoindre une campagne : publishers uniquement (403 pour un advertiser).
                        // Le statut ACTIVE du publisher est vérifié ensuite par ProfileApi (409).
                        .requestMatchers(HttpMethod.POST, "/api/campaigns/*/participations").hasRole(PUBLISHER)

                        // --- Postback (US3) ---
                        // Déclarer une vente ou une inscription : annonceurs uniquement.
                        // (Quelle campagne ? -> contrôle de propriété dans PostbackServiceImpl.)
                        .requestMatchers(HttpMethod.POST, "/api/postbacks").hasRole(ADVERTISER)

                        // --- Validation des commissions (US5) ---
                        // Valider ou refuser : annonceurs uniquement (un publisher ne valide pas sa commission).
                        // (Quelle commission ? -> contrôle de propriété dans CommissionServiceImpl.)
                        .requestMatchers(HttpMethod.PATCH,
                                "/api/commissions/*/validate", "/api/commissions/*/reject").hasRole(ADVERTISER)

                        // --- Tableaux de bord (US6) ---
                        // Chacun ses données : l'identité vient du token, la propriété est dans les requêtes.
                        .requestMatchers(HttpMethod.GET, "/api/dashboard/participations").hasRole(PUBLISHER)
                        .requestMatchers(HttpMethod.GET, "/api/dashboard/campaigns", "/api/dashboard/campaigns/*")
                        .hasRole(ADVERTISER)
                        .requestMatchers(HttpMethod.GET, "/api/dashboard/commissions").hasAnyRole(PUBLISHER, ADVERTISER)

                        // --- Supervision (brief 3, US4) ---
                        // Sondes lues par Kubernetes / le load balancer, qui n'ont pas de JWT.
                        // Sans token : {"status":"UP"} seulement (show-details=when-authorized).
                        // "/**" couvre aussi /actuator/health lui-même (zéro segment ou plus).
                        // GET seulement : la lecture, jamais une action (loggers, shutdown...).
                        .requestMatchers(HttpMethod.GET, "/actuator/health/**", "/actuator/info").permitAll()
                        // Métriques (US4/US5) : chiffres internes du business -> admin uniquement.
                        .requestMatchers(HttpMethod.GET, "/actuator/metrics", "/actuator/metrics/**").hasRole(ADMIN)
                        // Tout autre /actuator/** (env, heapdump...) tombe dans le refus ci-dessous.

                        // Refus par défaut : une route oubliée ici est fermée, pas ouverte.
                        .anyRequest().denyAll())
                .build();
    }
}
