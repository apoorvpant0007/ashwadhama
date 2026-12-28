package health.ashwadhama.health;

import java.util.UUID;

public record RecordView(UUID id, UUID memberId, String conditionName,
    HealthCondition.Category category, Integer onsetAge, MedicalRecord.Severity severity,
    MedicalRecord.Status status, String notes) {}
