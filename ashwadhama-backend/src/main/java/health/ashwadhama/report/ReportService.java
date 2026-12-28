package health.ashwadhama.report;

import health.ashwadhama.analysis.*;
import health.ashwadhama.family.*;
import health.ashwadhama.health.*;
import java.time.LocalDate;
import java.util.*;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.*;
import static java.util.stream.Collectors.*;

@Service
public class ReportService {
    public record Line(String name, String relation, int generation, boolean living, Integer onsetAge,
                       MedicalRecord.Severity severity, MedicalRecord.Status status) {}
    public record Brief(LocalDate generatedOn, int mappedMembers, int medicalRecords,
                        Map<Lineage,Map<String,List<Line>>> byLineage,
                        PatternEngine.Result analysis, HistoryModel.Result modelReview,
                        List<String> questions) {}

    private final AnalysisService analysis;
    private final PatternEngine engine;
    private final HistoryModel model;
    ReportService(AnalysisService analysis, PatternEngine engine, HistoryModel model) {
        this.analysis = analysis;
        this.engine = engine;
        this.model = model;
    }

    @Transactional(readOnly=true,isolation=Isolation.REPEATABLE_READ)
    public Brief summary() {
        var history = analysis.snapshot();
        var result = engine.analyze(history);
        var review = model.review(history);
        Map<Lineage,Map<String,List<Line>>> sections = history.entries().stream().collect(groupingBy(
            e -> e.member().lineage(), () -> new EnumMap<>(Lineage.class),
            groupingBy(e -> e.record().conditionName(), () -> new TreeMap<>(String.CASE_INSENSITIVE_ORDER),
                mapping(this::line,toList()))));
        var questions = new LinkedHashSet<String>();
        review.reviews().stream().filter(HistoryModel.Review::suggested).limit(2)
            .map(HistoryModel.Review::question).forEach(questions::add);
        result.patterns().forEach(p -> questions.add(p.discussionTopic()));
        questions.add("Which additional family history details should I collect before our next visit?");
        return new Brief(LocalDate.now(),history.people().size(),history.entries().size(),sections,
            result,review,List.copyOf(questions));
    }

    private Line line(FamilyHistory.Entry e) {
        var m = e.member();
        var r = e.record();
        return new Line(m.name(),m.relation(),m.generation(),m.living(),r.onsetAge(),r.severity(),r.status());
    }
}
