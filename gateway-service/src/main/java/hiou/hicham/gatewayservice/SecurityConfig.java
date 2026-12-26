package hiou.hicham.gatewayservice;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.convert.converter.Converter;
import org.springframework.http.HttpMethod;
import org.springframework.security.authentication.AbstractAuthenticationToken;
import org.springframework.security.config.annotation.web.reactive.EnableWebFluxSecurity;
import org.springframework.security.config.web.server.ServerHttpSecurity;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.server.resource.authentication.ReactiveJwtAuthenticationConverterAdapter;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationConverter;
import org.springframework.security.web.server.SecurityWebFilterChain;
import reactor.core.publisher.Mono;

import java.util.Collection;
import java.util.List;
import java.util.Map;

/**
 * Premiere ligne de defense : aucune requete sans JWT valide n'atteint les microservices.
 * Les services (credit, notification, audit) re-verifient eux-memes le token et les roles.
 */
@Configuration
@EnableWebFluxSecurity
public class SecurityConfig {

    @Bean
    SecurityWebFilterChain springSecurityFilterChain(ServerHttpSecurity http) {
        return http
                .csrf(ServerHttpSecurity.CsrfSpec::disable)
                .cors(ServerHttpSecurity.CorsSpec::disable) // le CORS est gere par Spring Cloud Gateway (application.yml)
                .authorizeExchange(ex -> ex
                        .pathMatchers(HttpMethod.OPTIONS, "/**").permitAll()
                        .pathMatchers("/actuator/health/**").permitAll()
                        // Les outils MCP sont reserves aux appels internes (agent IA) : jamais exposes par la Gateway
                        .pathMatchers("/*/mcp", "/*/mcp/**").denyAll()
                        // Ouverture de compte : un inscrit sans role peut deposer son dossier, seul ADMIN le valide
                        .pathMatchers("/CUSTOMER-SERVICE/onboarding/admin/**").hasRole("ADMIN")
                        .pathMatchers("/CUSTOMER-SERVICE/onboarding/**").authenticated()
                        // Chat Telegram integre a l'espace client (le bot re-valide le JWT et le role CLIENT)
                        .pathMatchers("/EBANK-BOT/web-chat/**").hasRole("CLIENT")
                        // Clients, comptes et assistant IA (qui dispose des outils clients/comptes) : reserves aux conseillers
                        .pathMatchers("/CUSTOMER-SERVICE/**", "/EBANK-SERVICE/**", "/EBANK-BOT/**").hasRole("CONSEILLER")
                        // Credits, notifications, audit : reserves aux roles metier (l'inscription etant libre, "authentifie" ne suffit pas)
                        .pathMatchers("/CREDIT-SERVICE/**", "/AUDIT-SERVICE/**").hasAnyRole("CLIENT", "CONSEILLER", "ANALYSTE")
                        .pathMatchers("/NOTIFICATION-SERVICE/**").hasAnyRole("CLIENT", "CONSEILLER")
                        .anyExchange().denyAll())
                .oauth2ResourceServer(o -> o.jwt(j -> j.jwtAuthenticationConverter(jwtConverter())))
                .build();
    }

    private Converter<Jwt, Mono<AbstractAuthenticationToken>> jwtConverter() {
        JwtAuthenticationConverter converter = new JwtAuthenticationConverter();
        converter.setJwtGrantedAuthoritiesConverter(jwt -> {
            Object realmAccess = jwt.getClaim("realm_access");
            if (realmAccess instanceof Map<?, ?> map && map.get("roles") instanceof Collection<?> roles) {
                return roles.stream()
                        .map(r -> (GrantedAuthority) new SimpleGrantedAuthority("ROLE_" + r))
                        .toList();
            }
            return List.of();
        });
        return new ReactiveJwtAuthenticationConverterAdapter(converter);
    }
}
