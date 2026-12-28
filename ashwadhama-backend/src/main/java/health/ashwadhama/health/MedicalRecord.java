package health.ashwadhama.health;

import jakarta.persistence.*;
import java.util.UUID;

@Entity
@Table(name="medical_records")
public class MedicalRecord {
    public enum Severity { MILD, MODERATE, SEVERE, UNKNOWN }
    public enum Status { ACTIVE, MANAGED, RESOLVED, UNKNOWN }

    @Id @GeneratedValue(strategy=GenerationType.UUID) UUID id;
    @Column(updatable=false) UUID ownerId;
    @Column(updatable=false) UUID memberId;
    @Embedded HealthCondition condition;
    Integer onsetAge;
    @Enumerated(EnumType.STRING) Severity severity;
    @Enumerated(EnumType.STRING) Status status;
    String notes;

    protected MedicalRecord() {}
    MedicalRecord(UUID owner, UUID member) {
        this.ownerId = owner;
        this.memberId = member;
    }
    void apply(RecordInput in) {
        condition = new HealthCondition(in.conditionName(),in.category());
        onsetAge = in.onsetAge();
        severity = in.severity();
        status = in.status();
        notes = in.notes();
    }
    RecordView view() {
        return new RecordView(id,memberId,condition.name,condition.category,onsetAge,severity,status,notes);
    }
}
