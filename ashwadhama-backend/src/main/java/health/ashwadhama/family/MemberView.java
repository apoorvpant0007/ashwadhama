package health.ashwadhama.family;

import java.time.LocalDate;
import java.util.UUID;

public record MemberView(UUID id, String name, String relation, int generation, Lineage lineage,
                         LocalDate birthDate, boolean living, String notes) {
    public boolean isSubject() {
        return lineage==Lineage.SELF && (relation.equalsIgnoreCase("self") || relation.equalsIgnoreCase("you"));
    }
}
