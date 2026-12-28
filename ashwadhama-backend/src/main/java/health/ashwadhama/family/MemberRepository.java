package health.ashwadhama.family;

import java.util.*;
import org.springframework.data.jpa.repository.JpaRepository;

interface MemberRepository extends JpaRepository<FamilyMember,UUID> {
    List<FamilyMember> findByOwnerIdOrderByGenerationAscNameAscIdAsc(UUID ownerId);
    Optional<FamilyMember> findByOwnerIdAndId(UUID ownerId, UUID id);
}
