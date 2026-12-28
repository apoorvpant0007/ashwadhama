package health.ashwadhama.health;

import jakarta.persistence.*;
import jakarta.validation.constraints.*;

@Embeddable
public class HealthCondition {
    public enum Category { CARDIOVASCULAR, METABOLIC, ENDOCRINE, NEUROLOGICAL, RESPIRATORY, ONCOLOGY, OTHER }
    @Column(name="condition_name",length=120)
    String name;
    @Enumerated(EnumType.STRING)
    Category category;

    protected HealthCondition() {}
    HealthCondition(String name, Category category) {
        this.name = name.strip().replaceAll("\\s+"," ");
        this.category = category;
    }
}
