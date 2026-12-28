package health.ashwadhama.analysis;

import health.ashwadhama.family.FamilyService;
import health.ashwadhama.health.HistoryService;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.*;

@Service
@Transactional(readOnly=true,isolation=Isolation.REPEATABLE_READ)
public class AnalysisService {
    private final FamilyService family;
    private final HistoryService records;
    private final PatternEngine engine;

    AnalysisService(FamilyService family, HistoryService records, PatternEngine engine) {
        this.family = family;
        this.records = records;
        this.engine = engine;
    }

    public FamilyHistory snapshot() {
        return FamilyHistory.of(family.list(null),records.list(null,null,null));
    }

    public PatternEngine.Result patterns() { return engine.analyze(snapshot()); }
}
