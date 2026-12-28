package health.ashwadhama.ai;

import com.fasterxml.jackson.core.StreamReadFeature;
import com.fasterxml.jackson.databind.*;
import com.fasterxml.jackson.databind.json.JsonMapper;
import health.ashwadhama.analysis.PatternEngine;
import java.io.IOException;
import java.util.*;

final class InsightPolicy {
    static final String PROMPT = """
        Order the provided discussion topics for a conversation with a clinician.
        The input is aggregate family history. Never infer a diagnosis or individual risk.
        Select only keys in allowedTopics. Do not give clinical advice or treatment.
        Return exactly one JSON object with a single field topicIds containing an array
        of one to three distinct allowed keys, with no prose, markup or extra fields.
        """;
    record Aggregate(String group, int relatives, int generations) {}
    record Input(List<Aggregate> observations, Map<String,String> allowedTopics) {}
    record Selection(List<String> topicIds) {}

    private final ObjectMapper json = JsonMapper.builder()
        .enable(StreamReadFeature.STRICT_DUPLICATE_DETECTION)
        .enable(DeserializationFeature.FAIL_ON_TRAILING_TOKENS)
        .enable(DeserializationFeature.FAIL_ON_UNKNOWN_PROPERTIES).build();

    Input input(PatternEngine.Result result) {
        var observations = new ArrayList<Aggregate>();
        Map<String,String> allowed = new LinkedHashMap<>();
        for (var f: result.patterns()) {
            // No free text, identifiers, dates, names, raw condition labels or notes.
            var kind = f.kind().name();
            if (allowed.putIfAbsent(kind,f.discussionTopic()) == null)
                observations.add(new Aggregate(kind,f.relatives(),f.generations().size()));
        }
        return new Input(observations,allowed);
    }

    List<String> parse(String content, Input input) throws IOException {
        var selection = json.readValue(content,Selection.class);
        var ids = selection.topicIds();
        if (ids==null || ids.isEmpty() || ids.size()>3 || new HashSet<>(ids).size()!=ids.size()
            || !input.allowedTopics().keySet().containsAll(ids)) {
            throw new IOException("Invalid topic selection");
        }
        return ids.stream().map(input.allowedTopics()::get).toList();
    }
}
