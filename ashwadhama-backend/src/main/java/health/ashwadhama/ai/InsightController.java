package health.ashwadhama.ai;

import health.ashwadhama.analysis.AnalysisService;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/ai")
public class InsightController {
    private final AnalysisService analysis;
    private final AiInsightService ai;
    InsightController(AnalysisService analysis, AiInsightService ai) {
        this.analysis = analysis;
        this.ai = ai;
    }

    @PostMapping("/insights")
    public AiInsightService.Response insights(@Valid @RequestBody AiInsightService.Request input) {
        return ai.insights(analysis.patterns(),input.consentToAggregateProcessing());
    }
}
