package health.ashwadhama.ai;

import com.fasterxml.jackson.databind.ObjectMapper;
import health.ashwadhama.analysis.PatternEngine;
import java.io.IOException;
import java.net.URI;
import java.net.http.*;
import java.time.Duration;
import java.util.*;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

@Service
public class ControlledInsights implements AiInsightService {
    private final InsightPolicy policy = new InsightPolicy();
    private final HttpClient client = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(3))
        .followRedirects(HttpClient.Redirect.NEVER).build();
    private final ObjectMapper json;
    private final URI endpoint;
    private final String apiKey;
    private final String model;

    ControlledInsights(ObjectMapper json, @Value("${app.ai.enabled}") boolean enabled,
        @Value("${app.ai.endpoint}") String url, @Value("${app.ai.api-key}") String apiKey,
        @Value("${app.ai.model}") String model) {
        this.json = json;
        this.apiKey = apiKey;
        this.model = model;
        endpoint = enabled ? URI.create(url) : null;
        if (enabled && (!"https".equalsIgnoreCase(endpoint.getScheme()) || endpoint.getHost()==null
            || endpoint.getUserInfo()!=null || endpoint.getQuery()!=null || endpoint.getFragment()!=null
            || apiKey.isBlank() || model.isBlank())) {
            throw new IllegalStateException("AI requires an HTTPS completion endpoint, key and model");
        }
    }

    @Override
    public Response insights(PatternEngine.Result result, boolean consent) {
        var input = policy.input(result);
        var local = new ArrayList<>(input.allowedTopics().values());
        if (local.isEmpty()) local.add("Which family health details should I collect for my next appointment?");
        if (!consent || endpoint==null || input.observations().isEmpty())
            return new Response("LOCAL",local,PatternEngine.DISCLAIMER);
        try {
            var body = Map.of("model",model,"max_tokens",100,
                "response_format",Map.of("type","json_object"),
                "messages",List.of(Map.of("role","system","content",InsightPolicy.PROMPT),
                    Map.of("role","user","content",json.writeValueAsString(input))));
            var req = HttpRequest.newBuilder(endpoint).timeout(Duration.ofSeconds(8))
                .header("Authorization","Bearer "+apiKey).header("Content-Type","application/json")
                .POST(HttpRequest.BodyPublishers.ofByteArray(json.writeValueAsBytes(body))).build();
            var response = client.send(req,HttpResponse.BodyHandlers.ofByteArray());
            if (response.statusCode()!=200 || response.body().length>32768)
                throw new IOException("Provider response unavailable");
            var content = json.readTree(response.body()).at("/choices/0/message/content");
            if (!content.isTextual() || content.textValue().length()>512) throw new IOException("Invalid response");
            return new Response("AI_SELECTED",policy.parse(content.textValue(),input),PatternEngine.DISCLAIMER);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        } catch (IOException | RuntimeException ignored) {
            // Never log provider payloads, credentials or family data.
        }
        return new Response("LOCAL_FALLBACK",local,PatternEngine.DISCLAIMER);
    }
}
