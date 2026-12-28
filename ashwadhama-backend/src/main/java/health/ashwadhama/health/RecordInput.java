package health.ashwadhama.health;

import jakarta.validation.constraints.*;

public record RecordInput(
    @NotBlank @Size(max=120) String conditionName,
    @NotNull HealthCondition.Category category,
    @Min(0) @Max(125) Integer onsetAge,
    @NotNull MedicalRecord.Severity severity,
    @NotNull MedicalRecord.Status status,
    @Size(max=2000) String notes
) {}
