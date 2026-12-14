package com.barberhub.api.config;

import com.barberhub.api.error.ManejadorErrores;
import com.barberhub.api.seguridad.TokenService;
import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationConverter;
import org.springframework.security.oauth2.server.resource.authentication.JwtGrantedAuthoritiesConverter;
import org.springframework.security.web.SecurityFilterChain;

import java.io.IOException;
import java.util.List;

/**
 * Seguridad sin sesión: cada petición lleva "Authorization: Bearer <JWT>".
 * Los permisos por rol están aquí, en una tabla, igual que en el contrato OpenAPI.
 */
@Configuration
public class SecurityConfig {

    private static final String CLIENTE = "CLIENTE";
    private static final String RECEPCION = "RECEPCION";

    @Bean
    public SecurityFilterChain filtros(HttpSecurity http, ObjectMapper json) throws Exception {
        http.csrf(c -> c.disable())
            .sessionManagement(s -> s.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
            .authorizeHttpRequests(a -> a
                // Públicos
                .requestMatchers("/openapi.yaml", "/swagger-ui/**", "/swagger-ui.html", "/v3/api-docs/**",
                        "/uploads/**", "/error").permitAll()
                .requestMatchers(HttpMethod.POST, "/auth/registro", "/auth/login").permitAll()
                .requestMatchers(HttpMethod.GET, "/barberia", "/barberia/dias-especiales", "/servicios/*",
                        "/barberos", "/barberos/*", "/barberos/*/horario").permitAll()
                .requestMatchers(HttpMethod.GET, "/servicios").permitAll()   // inactivos: se comprueba el rol en el servicio
                // Cliente
                .requestMatchers(HttpMethod.GET, "/usuarios/me/reservas").hasRole(CLIENTE)
                // Cliente o recepción
                .requestMatchers("/usuarios/me", "/usuarios/me/**").hasAnyRole(CLIENTE, RECEPCION)
                .requestMatchers(HttpMethod.GET, "/disponibilidad", "/disponibilidad/barberos")
                        .hasAnyRole(CLIENTE, RECEPCION)
                .requestMatchers(HttpMethod.POST, "/reservas", "/reservas/*/cancelar").hasAnyRole(CLIENTE, RECEPCION)
                .requestMatchers(HttpMethod.GET, "/reservas/*").hasAnyRole(CLIENTE, RECEPCION)
                // Recepción (todo lo demás: agenda, listados, gestión de catálogo, barberos, horarios y clientes)
                .requestMatchers("/agenda", "/reservas", "/reservas/**", "/clientes", "/clientes/**",
                        "/servicios", "/servicios/**", "/barberos", "/barberos/**", "/barberia/**").hasRole(RECEPCION)
                .anyRequest().authenticated())
            .oauth2ResourceServer(o -> o
                .jwt(j -> j.jwtAuthenticationConverter(convertidorRoles()))
                .authenticationEntryPoint((req, res, ex) -> {
                    boolean conToken = req.getHeader("Authorization") != null;
                    escribir(res, json, HttpStatus.UNAUTHORIZED, conToken ? "TOKEN_NO_VALIDO" : "NO_AUTENTICADO",
                            conToken ? "La sesión ha caducado o no es válida. Vuelve a iniciar sesión."
                                     : "Debes iniciar sesión");
                })
                .accessDeniedHandler((req, res, ex) -> escribir(res, json, HttpStatus.FORBIDDEN, "SIN_PERMISO",
                        "No tienes permiso para esta operación")))
            .exceptionHandling(e -> e
                .authenticationEntryPoint((req, res, ex) -> escribir(res, json, HttpStatus.UNAUTHORIZED,
                        "NO_AUTENTICADO", "Debes iniciar sesión"))
                .accessDeniedHandler((req, res, ex) -> escribir(res, json, HttpStatus.FORBIDDEN, "SIN_PERMISO",
                        "No tienes permiso para esta operación")));
        return http.build();
    }

    @Bean
    public JwtDecoder jwtDecoder(TokenService tokens) {
        return tokens.decoder();
    }

    @Bean
    public PasswordEncoder passwordEncoder() {
        return new BCryptPasswordEncoder(10);
    }

    private static JwtAuthenticationConverter convertidorRoles() {
        JwtGrantedAuthoritiesConverter roles = new JwtGrantedAuthoritiesConverter();
        roles.setAuthoritiesClaimName("rol");
        roles.setAuthorityPrefix("ROLE_");
        JwtAuthenticationConverter c = new JwtAuthenticationConverter();
        c.setJwtGrantedAuthoritiesConverter(roles);
        return c;
    }

    private static void escribir(HttpServletResponse res, ObjectMapper json, HttpStatus estado, String codigo,
                                 String mensaje) throws IOException {
        res.setStatus(estado.value());
        res.setContentType(MediaType.APPLICATION_JSON_VALUE);
        res.setCharacterEncoding("UTF-8");
        json.writeValue(res.getOutputStream(),
                ManejadorErrores.respuesta(estado, codigo, mensaje, List.of()).getBody());
    }
}
