package health.ashwadhama.health;

import health.ashwadhama.family.Lineage;
import java.util.*;
import org.springframework.data.jpa.repository.*;

interface MedicalRecordRepository extends JpaRepository<MedicalRecord,UUID> {
    Optional<MedicalRecord> findByOwnerIdAndMemberIdAndId(UUID owner, UUID member, UUID id);

    @Query("""
        select r from MedicalRecord r, FamilyMember m
        where r.ownerId = :owner and m.ownerId = :owner and r.memberId = m.id
          and r.memberId = coalesce(:member,r.memberId)
          and r.condition.category = coalesce(:category,r.condition.category)
          and m.lineage = coalesce(:lineage,m.lineage)
        order by r.condition.name, r.id
        """)
    List<MedicalRecord> search(UUID owner, UUID member, HealthCondition.Category category, Lineage lineage);
}
