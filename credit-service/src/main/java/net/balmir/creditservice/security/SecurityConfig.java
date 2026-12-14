package net.balmir.creditservice.security;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.convert.converter.Converter;
import org.springframework.security.authentication.AbstractAuthenticationToken;
import org.springframework.security.config.Customizer;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationConverter;
import org.springframework.security.web.SecurityFilterChain;

import java.util.Collection;
import java.util.List;
import java.util.Map;

/**
 * API protegee par OAuth2 / JWT (Keycloak). Les droits sont verifies cote serveur:
 * - CLIENT: deposer une demande et consulter ses propres demandes;
 * - ADVISOR: consulter toutes les demandes et les traiter.
 */
@Configuration
public class SecurityConfig {

    @Bean
    SecurityFilterChain filterChain(HttpSecurity http, ServiceKeyFilter serviceKeyFilter) throws Exception {
        http
                .csrf(csrf -> csrf.disable())
                .addFilterBefore(serviceKeyFilter, org.springframework.security.oauth2.server.resource.web.authentication.BearerTokenAuthenticationFilter.class)
                .cors(Customizer.withDefaults())
                .sessionManagement(s -> s.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                .authorizeHttpRequests(auth -> auth
                        .requestMatchers("/actuator/health/**", "/v3/api-docs/**", "/swagger-ui/**", "/swagger-ui.html").permitAll()
                        .requestMatchers("/mcp/**").hasRole("BOT")
                        .requestMatchers("/telegram/**").hasRole("CLIENT")
                        .requestMatchers(org.springframework.http.HttpMethod.POST, "/credits").hasRole("CLIENT")
                        .requestMatchers("/credits/mine").hasRole("CLIENT")
                        .requestMatchers(org.springframework.http.HttpMethod.GET, "/credits").hasRole("ADVISOR")
                        .requestMatchers(org.springframework.http.HttpMethod.GET, "/credits/dashboard").hasRole("ADVISOR")
                        .requestMatchers(org.springframework.http.HttpMethod.POST, "/credits/*/decision").hasRole("ADVISOR")
                        .requestMatchers(org.springframework.http.HttpMethod.GET, "/credits/*").hasRole("CLIENT")
                        .anyRequest().denyAll())
                .oauth2ResourceServer(oauth -> oauth.jwt(jwt -> jwt.jwtAuthenticationConverter(keycloakConverter())));
        return http.build();
    }

    /** Transforme realm_access.roles de Keycloak en autorites ROLE_xxx. */
    static Converter<Jwt, AbstractAuthenticationToken> keycloakConverter() {
        JwtAuthenticationConverter converter = new JwtAuthenticationConverter();
        converter.setJwtGrantedAuthoritiesConverter(SecurityConfig::realmRoles);
        return converter;
    }

    @SuppressWarnings("unchecked")
    private static Collection<GrantedAuthority> realmRoles(Jwt jwt) {
        Object realmAccess = jwt.getClaim("realm_access");
        if (realmAccess instanceof Map<?, ?> map && map.get("roles") instanceof List<?> roles) {
            return roles.stream()
                    .map(r -> (GrantedAuthority) new SimpleGrantedAuthority("ROLE_" + r))
                    .toList();
        }
        return List.of();
    }
}
