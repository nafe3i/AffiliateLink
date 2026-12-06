package com.affiliatelink.security.config;

import jakarta.servlet.DispatcherType;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.web.SecurityFilterChain;

@Configuration
@EnableWebSecurity
public class SecurityConfig {


    @Bean
    public SecurityFilterChain securityFilterChain(HttpSecurity http) {
        return http
                .csrf(AbstractHttpConfigurer::disable)
                .sessionManagement(session ->
                        session.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                .httpBasic(AbstractHttpConfigurer::disable)
                .formLogin(AbstractHttpConfigurer::disable)
                .logout(AbstractHttpConfigurer::disable)
                .authorizeHttpRequests(auth -> {
                            auth.dispatcherTypeMatchers(DispatcherType.ERROR).permitAll();
                            auth.requestMatchers(HttpMethod.POST, "/api/advertisers", "/api/publishers").permitAll();
                            auth.requestMatchers(HttpMethod.POST, "/api/auth/login").permitAll();
                            auth.anyRequest().permitAll();
                            // TODO US3 : remplacer par authenticated() quand le filtre JWT existera
                        }
                )
                .build();
    }
}
