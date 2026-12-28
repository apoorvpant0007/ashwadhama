package health.ashwadhama.family;

import jakarta.validation.constraints.*;
import java.time.LocalDate;

public record MemberInput(
    @NotBlank @Size(max=100) String name,
    @NotBlank @Size(max=64) String relation,
    @NotNull @Min(1) @Max(3) Integer generation,
    @NotNull Lineage lineage,
    @PastOrPresent LocalDate birthDate,
    @NotNull Boolean living,
    @Size(max=2000) String notes
) {}
