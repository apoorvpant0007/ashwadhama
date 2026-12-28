package health.ashwadhama.user;

import io.swagger.v3.oas.annotations.security.SecurityRequirements;
import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import java.time.Instant;
import java.util.Locale;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;
import static java.nio.charset.StandardCharsets.UTF_8;
import static org.springframework.http.HttpStatus.*;

@RestController
@RequestMapping("/api/auth")
@SecurityRequirements
public class AuthController {
    public record Register(@NotBlank @Size(max=100) String fullName,
                           @NotBlank @Email @Size(max=254) String email,
                           @NotBlank @Size(min=10,max=72) String password) {}
    public record Login(@NotBlank @Email @Size(max=254) String email,
                        @NotBlank @Size(max=72) String password) {}
    public record Session(String accessToken, String tokenType, Instant expiresAt, UserProfile user) {}

    private final UserRepository users;
    private final BCryptPasswordEncoder bcrypt;
    private final TokenService tokens;
    private final String dummy;

    AuthController(UserRepository users, BCryptPasswordEncoder bcrypt, TokenService tokens) {
        this.users = users;
        this.bcrypt = bcrypt;
        this.tokens = tokens;
        this.dummy = bcrypt.encode(java.util.UUID.randomUUID().toString());
    }

    @PostMapping("/register")
    @ResponseStatus(CREATED)
    public Session register(@RequestBody @Valid Register request) {
        checkLength(request.password());
        String email = request.email().strip().toLowerCase(Locale.ROOT);
        if (users.findByEmail(email).isPresent()) throw new ResponseStatusException(CONFLICT,"Email unavailable");
        var user = new User(request.fullName().strip(),email,bcrypt.encode(request.password()));
        return tokens.issue(users.saveAndFlush(user));
    }

    @PostMapping("/login")
    public Session login(@RequestBody @Valid Login request) {
        checkLength(request.password());
        var user = users.findByEmail(request.email().strip().toLowerCase(Locale.ROOT));
        boolean matches = bcrypt.matches(request.password(),user.map(u -> u.passwordHash).orElse(dummy));
        if (!matches || user.isEmpty()) throw new BadCredentialsException("Invalid credentials");
        return tokens.issue(user.get());
    }

    private void checkLength(String password) {
        if (password.getBytes(UTF_8).length > 72)
            throw new ResponseStatusException(BAD_REQUEST,"Password exceeds 72 UTF-8 bytes");
    }
}
