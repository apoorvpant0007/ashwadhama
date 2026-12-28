package health.ashwadhama.user;

import java.util.*;
import org.springframework.data.jpa.repository.JpaRepository;

interface UserRepository extends JpaRepository<User, UUID> {
    Optional<User> findByEmail(String email);
}
