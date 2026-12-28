package health.ashwadhama.family;

import java.util.*;
import org.springframework.data.jpa.repository.JpaRepository;

interface RelationshipRepository extends JpaRepository<Relationship, UUID> {
    List<Relationship> findByOwnerIdOrderById(UUID owner);
    Optional<Relationship> findByOwnerIdAndId(UUID owner, UUID id);
}
