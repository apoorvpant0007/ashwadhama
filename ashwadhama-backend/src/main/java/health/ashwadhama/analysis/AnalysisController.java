package health.ashwadhama.analysis;

import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/analysis")
public class AnalysisController {
    private final AnalysisService analysis;
    private final HistoryModel model;
    AnalysisController(AnalysisService analysis, HistoryModel model) {
        this.analysis = analysis;
        this.model = model;
    }

    @GetMapping("/model")
    public HistoryModel.Result modelReview() { return model.review(analysis.snapshot()); }

    @GetMapping("/patterns")
    public PatternEngine.Result patterns() { return analysis.patterns(); }
}
