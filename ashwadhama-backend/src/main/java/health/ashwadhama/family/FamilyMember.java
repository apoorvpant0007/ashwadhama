package health.ashwadhama.family;

import jakarta.persistence.*;
import java.time.LocalDate;
import java.util.UUID;

@Entity
@Table(name="family_members")
public class FamilyMember {
    @Id @GeneratedValue(strategy=GenerationType.UUID)
    UUID id;
    @Column(updatable=false) UUID ownerId;
    String name;
    String relation;
    int generation;
    @Enumerated(EnumType.STRING) Lineage lineage;
    LocalDate birthDate;
    boolean living;
    String notes;

    protected FamilyMember() {}
    FamilyMember(UUID ownerId) { this.ownerId = ownerId; }

    void apply(MemberInput input) {
        name = input.name().strip();
        relation = input.relation().strip();
        generation = input.generation();
        lineage = input.lineage();
        birthDate = input.birthDate();
        living = input.living();
        notes = input.notes();
    }

    MemberView view() {
        return new MemberView(id,name,relation,generation,lineage,birthDate,living,notes);
    }
}
