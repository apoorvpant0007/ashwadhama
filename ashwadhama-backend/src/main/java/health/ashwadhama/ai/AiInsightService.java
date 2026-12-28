package health.ashwadhama.ai;

import health.ashwadhama.analysis.PatternEngine;
import java.util.List;

public interface AiInsightService {
    record Request(@jakarta.validation.constraints.NotNull Boolean consentToAggregateProcessing) {}
    record Response(String source, List<String> discussionQuestions, String disclaimer) {}
    Response insights(PatternEngine.Result result, boolean consent);
}
