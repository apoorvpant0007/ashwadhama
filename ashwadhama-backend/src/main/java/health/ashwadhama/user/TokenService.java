package health.ashwadhama.user;

import java.time.*;
import java.util.*;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.*;
import org.springframework.stereotype.Service;
import static health.ashwadhama.common.config.SecurityConfig.*;

@Service
class TokenService {
    private final JwtEncoder encoder;
    private final Duration ttl;

    TokenService(JwtEncoder encoder, @Value("${app.jwt-ttl}") Duration ttl) {
        if (ttl.isNegative() || ttl.isZero() || ttl.compareTo(Duration.ofHours(24))>0)
            throw new IllegalArgumentException("JWT_TTL must be positive and at most 24 hours");
        this.encoder = encoder;
        this.ttl = ttl;
    }

    AuthController.Session issue(User user) {
        Instant now = Instant.now().truncatedTo(java.time.temporal.ChronoUnit.SECONDS);
        var claims = JwtClaimsSet.builder().issuer(ISSUER).audience(List.of(AUDIENCE))
            .subject(user.id.toString()).issuedAt(now).expiresAt(now.plus(ttl))
            .claim("scope","workspace").id(UUID.randomUUID().toString()).build();
        var header = JwsHeader.with(MacAlgorithm.HS256).type("JWT").build();
        var jwt = encoder.encode(JwtEncoderParameters.from(header,claims));
        return new AuthController.Session(jwt.getTokenValue(),"Bearer",claims.getExpiresAt(),user.profile());
    }
}
