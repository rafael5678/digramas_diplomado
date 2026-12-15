package com.redsalud.andina.entrada;

import com.redsalud.andina.comun.AccesoClinico;
import jakarta.servlet.http.HttpServletResponse;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.config.annotation.method.configuration.EnableMethodSecurity;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.oauth2.jwt.NimbusJwtDecoder;
import org.springframework.security.oauth2.core.OAuth2Error;
import org.springframework.security.oauth2.core.OAuth2TokenValidator;
import org.springframework.security.oauth2.core.OAuth2TokenValidatorResult;
import org.springframework.security.oauth2.jwt.JwtValidators;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationConverter;
import org.springframework.security.web.SecurityFilterChain;

/**
 * Configura Spring Security con OAuth2 Resource Server (JWT) para producción ({@code redsalud.seguridad.modo=jwt})
 * y mantiene compatibilidad por cabeceras en desarrollo/pruebas locales ({@code redsalud.seguridad.modo=cabeceras}).
 */
@Configuration
@EnableMethodSecurity
public class SeguridadJwtConfig {

    @Bean
    SecurityFilterChain securityFilterChain(HttpSecurity http,
                                            ApplicationEventPublisher eventos,
                                            @Value("${redsalud.seguridad.modo:cabeceras}") String modo) throws Exception {
        boolean modoJwt = "jwt".equalsIgnoreCase(modo);

        http
                .csrf(csrf -> csrf.disable())
                .sessionManagement(sm -> sm.sessionCreationPolicy(SessionCreationPolicy.STATELESS));

        if (modoJwt) {
            http
                    .authorizeHttpRequests(auth -> auth
                            .requestMatchers("/", "/index.html", "/auth/**", "/actuator/health").permitAll()
                            .anyRequest().authenticated()
                    )
                    .oauth2ResourceServer(oauth2 -> oauth2
                            .jwt(jwt -> jwt.jwtAuthenticationConverter(cognitoJwtConverter()))
                    )
                    .exceptionHandling(ex -> ex
                            .authenticationEntryPoint((req, res, authEx) -> {
                                eventos.publishEvent(new AccesoClinico(
                                        "anonimo", req.getRequestURI(), "jwt-ausente-o-invalido", false));
                                res.setStatus(HttpServletResponse.SC_UNAUTHORIZED);
                                res.setHeader("WWW-Authenticate", "Bearer");
                                res.setContentType("application/json");
                                res.getWriter().write("{\"error\":\"token bearer requerido o invalido\"}");
                            })
                            .accessDeniedHandler((req, res, denied) -> {
                                String actor = req.getUserPrincipal() != null ? req.getUserPrincipal().getName() : "anonimo";
                                eventos.publishEvent(new AccesoClinico(
                                        actor, req.getRequestURI(), "acceso-denegado-jwt", false));
                                res.setStatus(HttpServletResponse.SC_FORBIDDEN);
                                res.setContentType("application/json");
                                res.getWriter().write("{\"error\":\"acceso denegado\"}");
                            })
                    );
        } else {
            http.authorizeHttpRequests(auth -> auth.anyRequest().permitAll());
        }

        return http.build();
    }

    static JwtAuthenticationConverter cognitoJwtConverter() {
        JwtAuthenticationConverter converter = new JwtAuthenticationConverter();
        converter.setJwtGrantedAuthoritiesConverter(SeguridadJwtConfig::extraerAutoridades);
        return converter;
    }

    private static Collection<GrantedAuthority> extraerAutoridades(Jwt jwt) {
        List<GrantedAuthority> autoridades = new ArrayList<>();
        String rolPersonalizado = jwt.getClaimAsString("custom:rol");
        if (rolPersonalizado != null && !rolPersonalizado.isBlank()) {
            autoridades.add(new SimpleGrantedAuthority("ROLE_" + rolPersonalizado.trim().toUpperCase()));
        }
        List<String> grupos = jwt.getClaimAsStringList("cognito:groups");
        if (grupos != null) {
            for (String grupo : grupos) {
                if (grupo != null && !grupo.isBlank()) {
                    autoridades.add(new SimpleGrantedAuthority("ROLE_" + grupo.trim().toUpperCase()));
                }
            }
        }
        return autoridades;
    }

    @Bean
    @ConditionalOnMissingBean(JwtDecoder.class)
    @ConditionalOnProperty(name = "redsalud.seguridad.modo", havingValue = "jwt")
    JwtDecoder localJwtDecoder(
            @Value("${spring.security.oauth2.resourceserver.jwt.jwk-set-uri:}") String jwkSetUri,
            @Value("${spring.security.oauth2.resourceserver.jwt.issuer-uri:}") String issuerUri,
            @Value("${COGNITO_CLIENT_ID:}") String cognitoClientId) {
        if ((jwkSetUri == null || jwkSetUri.isBlank()) && (issuerUri == null || issuerUri.isBlank())) {
            throw new IllegalStateException("En modo jwt se requiere issuer-uri o jwk-set-uri");
        }
        if (cognitoClientId == null || cognitoClientId.isBlank()) {
            throw new IllegalStateException("En modo jwt se requiere COGNITO_CLIENT_ID");
        }

        NimbusJwtDecoder decoder = (jwkSetUri != null && !jwkSetUri.isBlank())
                ? NimbusJwtDecoder.withJwkSetUri(jwkSetUri).build()
                : NimbusJwtDecoder.withIssuerLocation(issuerUri).build();

        List<OAuth2TokenValidator<Jwt>> validators = new ArrayList<>();
        validators.add(issuerUri != null && !issuerUri.isBlank()
                ? JwtValidators.createDefaultWithIssuer(issuerUri)
                : JwtValidators.createDefault());
        validators.add(claimValidator("token_use", "access"));
        validators.add(claimValidator("client_id", cognitoClientId));
        decoder.setJwtValidator(new org.springframework.security.oauth2.core.DelegatingOAuth2TokenValidator<>(validators));
        return decoder;
    }

    private static OAuth2TokenValidator<Jwt> claimValidator(String claim, String expected) {
        return jwt -> expected.equals(jwt.getClaimAsString(claim))
                ? OAuth2TokenValidatorResult.success()
                : OAuth2TokenValidatorResult.failure(new OAuth2Error(
                        "invalid_token", "claim '" + claim + "' no coincide con el valor esperado", null));
    }
}
