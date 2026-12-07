package com.affiliatelink.security.config;

import com.affiliatelink.security.service.JwtService;
import com.affiliatelink.security.web.JwtAuthenticationFilter;
import com.affiliatelink.security.web.ProblemDetailAccessDeniedHandler;
import com.affiliatelink.security.web.ProblemDetailAuthenticationEntryPoint;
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
                        // Tout le reste exige un access token valide.
                        .anyRequest().authenticated())
                .build();
    }
}
