package health.ashwadhama.family;

import jakarta.persistence.*;
import jakarta.validation.constraints.NotNull;
import java.util.UUID;

@Entity
@Table(name="relationships")
public class Relationship {
    public enum Kind { PARENT, SPOUSE, SIBLING }
    public record Input(@NotNull UUID fromId, @NotNull UUID toId, @NotNull Kind kind) {}
    public record View(UUID id, UUID fromId, UUID toId, Kind kind) {}

    @Id @GeneratedValue(strategy=GenerationType.UUID) UUID id;
    UUID ownerId;
    UUID fromId;
    UUID toId;
    @Enumerated(EnumType.STRING) Kind kind;

    protected Relationship() {}
    Relationship(UUID owner, Input input) {
        ownerId = owner;
        fromId = input.fromId();
        toId = input.toId();
        kind = input.kind();
        // String ordering matches PostgreSQL's unsigned UUID ordering.
        if (kind != Kind.PARENT && fromId.toString().compareTo(toId.toString()) > 0) {
            fromId = input.toId();
            toId = input.fromId();
        }
    }
    View view() { return new View(id,fromId,toId,kind); }
}
