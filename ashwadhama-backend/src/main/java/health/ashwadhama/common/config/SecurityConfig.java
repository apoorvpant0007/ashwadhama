package health.ashwadhama.common.config;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.nimbusds.jose.jwk.source.ImmutableSecret;
import health.ashwadhama.common.exception.GlobalExceptionHandler.ErrorResponse;
import jakarta.servlet.DispatcherType;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.util.*;
import javax.crypto.SecretKey;
import javax.crypto.spec.SecretKeySpec;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.*;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.oauth2.core.*;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.*;
import org.springframework.security.web.*;
import org.springframework.security.web.access.AccessDeniedHandler;
import org.springframework.web.cors.*;
import static org.springframework.security.config.Customizer.withDefaults;

@Configuration
public class SecurityConfig {
    public static final String ISSUER = "ashwadhama";
    public static final String AUDIENCE = "ashwadhama-api";

    @Bean
    BCryptPasswordEncoder passwords() { return new BCryptPasswordEncoder(12); }

    @Bean
    SecretKey jwtKey(@Value("${app.jwt-secret}") String base64) {
        byte[] raw = Base64.getDecoder().decode(base64);
        if (raw.length < 32) throw new IllegalStateException("JWT_SECRET needs 32 or more random bytes encoded as Base64");
        return new SecretKeySpec(raw, "HmacSHA256");
    }

    @Bean
    JwtEncoder encoder(SecretKey key) { return new NimbusJwtEncoder(new ImmutableSecret<>(key)); }

    @Bean
    JwtDecoder decoder(SecretKey key) {
        var decoder = NimbusJwtDecoder.withSecretKey(key).macAlgorithm(MacAlgorithm.HS256).build();
        OAuth2TokenValidator<Jwt> claims = jwt -> {
            try {
                UUID.fromString(jwt.getSubject());
                if (jwt.getExpiresAt() != null && jwt.getAudience().contains(AUDIENCE))
                    return OAuth2TokenValidatorResult.success();
            } catch (IllegalArgumentException | NullPointerException ignored) {}
            return OAuth2TokenValidatorResult.failure(new OAuth2Error("invalid_token"));
        };
        decoder.setJwtValidator(new DelegatingOAuth2TokenValidator<>(
            JwtValidators.createDefaultWithIssuer(ISSUER), claims));
        return decoder;
    }

    @Bean
    CorsConfigurationSource origins(@Value("${app.cors-origin}") String origin) {
        var cors = new CorsConfiguration();
        cors.setAllowedOrigins(List.of(origin));
        cors.setAllowedMethods(List.of("GET","POST","PUT","DELETE","OPTIONS"));
        cors.setAllowedHeaders(List.of("Authorization","Content-Type"));
        var source = new UrlBasedCorsConfigurationSource();
        source.registerCorsConfiguration("/api/**", cors);
        return source;
    }

    @Bean
    SecurityFilterChain api(HttpSecurity http, ObjectMapper json) throws Exception {
        AuthenticationEntryPoint denied = (req,res,ex) -> {
            res.setHeader("WWW-Authenticate", "Bearer");
            writeError(res, json, ErrorResponse.of(HttpStatus.UNAUTHORIZED, "A valid bearer token is required"));
        };
        AccessDeniedHandler forbidden = (req,res,ex) -> writeError(res, json, ErrorResponse.forbidden());
        return http.csrf(c -> c.disable()).cors(withDefaults())
            .sessionManagement(s -> s.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
            .requestCache(c -> c.disable())
            .authorizeHttpRequests(a -> a
                .dispatcherTypeMatchers(DispatcherType.ERROR).permitAll()
                .requestMatchers("/api/auth/login","/api/auth/register","/actuator/health",
                    "/v3/api-docs","/v3/api-docs/**","/swagger-ui.html","/swagger-ui/**").permitAll()
                .requestMatchers("/api/**").hasAuthority("SCOPE_workspace")
                .anyRequest().denyAll())
            .exceptionHandling(e -> e.authenticationEntryPoint(denied).accessDeniedHandler(forbidden))
            .oauth2ResourceServer(o -> o.jwt(withDefaults()).authenticationEntryPoint(denied)
                .accessDeniedHandler(forbidden))
            .build();
    }

    private void writeError(HttpServletResponse response, ObjectMapper json, ErrorResponse error) throws IOException {
        response.setStatus(error.status());
        response.setContentType(MediaType.APPLICATION_JSON_VALUE);
        json.writeValue(response.getOutputStream(), error);
    }
}
