package com.renzozavala.billeterasegura.usuario;

import com.nimbusds.jose.jwk.source.ImmutableSecret;
import io.swagger.v3.oas.annotations.enums.SecuritySchemeType;
import io.swagger.v3.oas.annotations.security.SecurityScheme;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.List;
import javax.crypto.SecretKey;
import javax.crypto.spec.SecretKeySpec;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.authorization.AuthorizationDecision;
import org.springframework.security.config.Customizer;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.core.Authentication;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.oauth2.core.DelegatingOAuth2TokenValidator;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.JwtValidators;
import org.springframework.security.oauth2.jwt.NimbusJwtDecoder;
import org.springframework.security.oauth2.jwt.NimbusJwtEncoder;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.web.cors.CorsConfiguration;
import org.springframework.web.cors.CorsConfigurationSource;
import org.springframework.web.cors.UrlBasedCorsConfigurationSource;

@Configuration
@SecurityScheme(name = "token", type = SecuritySchemeType.HTTP, scheme = "bearer", bearerFormat = "JWT")
public class SeguridadConfig {

    @Bean
    SecurityFilterChain reglas(HttpSecurity http) throws Exception {
        return http
                // La API usa un token en cada pedido, no cookies, por eso no necesita CSRF.
                .csrf(csrf -> csrf.disable())
                .cors(Customizer.withDefaults())
                .sessionManagement(sesion -> sesion.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                .authorizeHttpRequests(rutas -> rutas
                        .requestMatchers("/api/auth/registro", "/api/auth/login", "/api/demo").permitAll()
                        .requestMatchers("/api-docs", "/swagger-ui/**", "/v3/api-docs/**").permitAll()
                        .requestMatchers("/actuator/health").permitAll()
                        .requestMatchers("/api/auth/yo", "/api/auth/bloquear", "/api/auth/salir").authenticated()
                        .requestMatchers("/api/pin/**", "/api/demo/mia").authenticated()
                        // Todo lo demas pide token y PIN, incluso las rutas que agreguemos despues.
                        .anyRequest().access((sesion, pedido) -> new AuthorizationDecision(conPin(sesion.get()))))
                .oauth2ResourceServer(servidor -> servidor.jwt(Customizer.withDefaults()))
                .build();
    }

    /** El navegador solo deja que nuestra web llame a la API. Cualquier otra pagina recibe un 403. */
    @Bean
    CorsConfigurationSource corsConfigurationSource(@Value("${app.web.origen}") String origen) {
        CorsConfiguration permiso = new CorsConfiguration();
        permiso.setAllowedOrigins(List.of(origen));
        permiso.setAllowedMethods(List.of("GET", "POST", "PUT"));
        permiso.setAllowedHeaders(List.of("Authorization", "Content-Type", "Idempotency-Key"));
        permiso.setMaxAge(Duration.ofHours(1));
        UrlBasedCorsConfigurationSource rutas = new UrlBasedCorsConfigurationSource();
        rutas.registerCorsConfiguration("/api/**", permiso);
        return rutas;
    }

    /** Quien no configuro un PIN entra solo con su contrasena. */
    private static boolean conPin(Authentication sesion) {
        return sesion != null
                && sesion.isAuthenticated()
                && sesion.getPrincipal() instanceof Jwt token
                && !token.hasClaim(AuthService.PIN_PENDIENTE);
    }

    @Bean
    PasswordEncoder codificador() {
        return new BCryptPasswordEncoder();
    }

    @Bean
    SecretKey claveJwt(@Value("${app.jwt.secret}") String secreto) {
        byte[] bytes = secreto.getBytes(StandardCharsets.UTF_8);
        if (bytes.length < 32) {
            throw new IllegalStateException("JWT_SECRET debe tener al menos 32 caracteres");
        }
        return new SecretKeySpec(bytes, "HmacSHA256");
    }

    @Bean
    JwtEncoder creadorDeTokens(SecretKey claveJwt) {
        return new NimbusJwtEncoder(new ImmutableSecret<>(claveJwt));
    }

    @Bean
    JwtDecoder lectorDeTokens(SecretKey claveJwt, SesionesCerradas cerradas) {
        NimbusJwtDecoder lector = NimbusJwtDecoder.withSecretKey(claveJwt).macAlgorithm(MacAlgorithm.HS256).build();
        // Ademas de la firma y la hora, revisa que la sesion no se haya cerrado.
        lector.setJwtValidator(new DelegatingOAuth2TokenValidator<>(JwtValidators.createDefault(), cerradas));
        return lector;
    }
}