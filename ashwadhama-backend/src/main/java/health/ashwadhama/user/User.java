package health.ashwadhama.user;

import jakarta.persistence.*;
import java.util.UUID;

@Entity
@Table(name="app_users")
public class User {
    @Id @GeneratedValue(strategy=GenerationType.UUID)
    UUID id;
    String fullName;
    String email;
    String passwordHash;

    protected User() {}
    User(String fullName, String email, String passwordHash) {
        this.fullName = fullName;
        this.email = email;
        this.passwordHash = passwordHash;
    }
    UserProfile profile() { return new UserProfile(id, fullName, email); }
}
