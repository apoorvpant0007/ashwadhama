package health.ashwadhama.user;

import java.security.Principal;
import java.util.UUID;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;
import static org.springframework.http.HttpStatus.UNAUTHORIZED;

@RestController
@RequestMapping("/api/users")
public class ProfileController {
    private final UserRepository users;
    ProfileController(UserRepository users) { this.users = users; }

    @GetMapping("/me")
    public UserProfile me(Principal principal) {
        return users.findById(UUID.fromString(principal.getName()))
            .map(User::profile).orElseThrow(() -> new ResponseStatusException(UNAUTHORIZED));
    }
}
