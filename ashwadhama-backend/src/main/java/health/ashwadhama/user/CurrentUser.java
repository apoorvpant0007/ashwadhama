package health.ashwadhama.user;

import jakarta.persistence.*;
import java.util.UUID;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ResponseStatusException;
import static org.springframework.http.HttpStatus.UNAUTHORIZED;

@Component
public class CurrentUser {
    private final EntityManager em;
    public CurrentUser(EntityManager em) { this.em = em; }

    public UUID id() {
        return UUID.fromString(SecurityContextHolder.getContext().getAuthentication().getName());
    }

    // Serialize concurrent graph mutations within one workspace only.
    public UUID lock() {
        UUID id = id();
        if (em.find(User.class,id,LockModeType.PESSIMISTIC_WRITE) == null)
            throw new ResponseStatusException(UNAUTHORIZED);
        return id;
    }
}
