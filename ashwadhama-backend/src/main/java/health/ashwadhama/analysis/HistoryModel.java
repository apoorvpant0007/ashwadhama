package health.ashwadhama.analysis;

import com.fasterxml.jackson.databind.ObjectMapper;
import health.ashwadhama.family.Lineage;
import health.ashwadhama.family.MemberView;
import java.io.IOException;
import java.util.*;
import org.springframework.core.io.ClassPathResource;
import org.springframework.stereotype.Component;

/** Per-condition documentation patterns only. No clinical outcomes were used for training. */
@Component
public final class HistoryModel {
    private static final List<String> FEATURES = List.of("relatives", "largestBranch",
        "mappedOnLargestBranchPct", "branchGenerations", "generations", "knownOnsets",
        "onsetSpan", "medianPairGap");
    private static final String NOTICE = "Experimental, trained on simulations. These are discussion prompts "
        + "about the records, not diagnoses, inherited risk estimates or screening instructions.";

    public enum Topic { MIXED, BRANCH, ONSET, BOTH, UNCERTAIN, OUT_OF_SCOPE }
    public record Evidence(int relatives, int paternal, int maternal, int shared, int generations,
                           int knownOnsets, Integer earliest, Integer latest) {}
    public record Review(String condition, Topic topic, Evidence evidence, String question) {
        public boolean suggested() { return topic != Topic.UNCERTAIN && topic != Topic.OUT_OF_SCOPE; }
    }
    public record Result(String modelVersion, List<Review> reviews, String disclaimer) {}
    private record Model(String version, List<Topic> labels, List<String> features,
                         double threshold, int[][][] trees) {}
    private final Model model;

    public HistoryModel(ObjectMapper json) throws IOException {
        try (var stream = new ClassPathResource("ml/history-patterns.json").getInputStream()) {
            model = json.readValue(stream, Model.class);
        }
        if (!model.features.equals(FEATURES) || model.trees.length == 0 ||
                !model.labels.equals(List.of(Topic.MIXED,Topic.BRANCH,Topic.ONSET,Topic.BOTH))
                || !(model.threshold > 0 && model.threshold <= 1))
            throw new IllegalStateException("Unsupported history model");
    }

    public Result review(FamilyHistory history) {
        var roster = history.people().stream().filter(p -> !p.isSubject()).toList();
        var groups = new TreeMap<String, Map<UUID, FamilyHistory.Entry>>(String.CASE_INSENSITIVE_ORDER);
        for (var e : history.entries()) {
            if (!e.member().isSubject())
                groups.computeIfAbsent(e.record().conditionName(), key -> new LinkedHashMap<>())
                    .putIfAbsent(e.member().id(), e);
        }
        var reviews = new ArrayList<Review>();
        groups.forEach((condition, people) -> {
            if (people.size() >= 2) reviews.add(classify(condition, roster, people.values()));
        });
        reviews.sort(Comparator.comparing(Review::suggested).reversed());
        return new Result(model.version, List.copyOf(reviews), NOTICE);
    }

    private Review classify(String condition, List<MemberView> roster, Collection<FamilyHistory.Entry> entries) {
        var counts = new EnumMap<Lineage, Set<Integer>>(Lineage.class);
        for (var side : Lineage.values()) counts.put(side, new HashSet<>());
        var generations = new HashSet<Integer>();
        var ages = new ArrayList<Integer>();
        int p = 0, m = 0;
        for (var e : entries) {
            var member = e.member();
            if (member.lineage() == Lineage.PATERNAL) p++;
            if (member.lineage() == Lineage.MATERNAL) m++;
            counts.get(member.lineage()).add(member.generation());
            generations.add(member.generation());
            if (e.record().onsetAge() != null) ages.add(e.record().onsetAge());
        }
        Collections.sort(ages);
        int n = entries.size(), largest = Math.max(p,m);
        var evidence = new Evidence(n,p,m,n-p-m,generations.size(),ages.size(),
            ages.isEmpty()?null:ages.getFirst(), ages.isEmpty()?null:ages.getLast());
        if (n > 8 || (!ages.isEmpty() && ages.getLast() > 95))
            return new Review(condition,Topic.OUT_OF_SCOPE,evidence,null);

        int mapped = 0, depth = 0;
        for (var s : List.of(Lineage.PATERNAL,Lineage.MATERNAL)) {
            if (largest == 0 || (s == Lineage.PATERNAL ? p : m) != largest) continue;
            mapped = Math.max(mapped, (int)roster.stream().filter(r -> r.lineage()==s).count());
            depth = Math.max(depth, counts.get(s).size());
        }
        var gaps = new ArrayList<Integer>();
        for (int i=0; i<ages.size(); i++)
            for (int j=0; j<i; j++) gaps.add(ages.get(i)-ages.get(j));
        Collections.sort(gaps);
        int k = gaps.size();
        int median = k == 0 ? -1 : (gaps.get((k-1)/2) + gaps.get(k/2))/2;
        int span = k == 0 ? -1 : ages.getLast()-ages.getFirst();
        Topic topic = predict(new int[]{n,largest,100*mapped/roster.size(),depth,generations.size(),
                                         ages.size(),span,median});
        String branch = p>m ? "paternal" : "maternal";
        String question = switch(topic) {
            case BRANCH -> "Which details about " + condition + " on my " + branch
                + " side should I confirm with relatives?";
            case ONSET -> "How should we interpret the reported ages at onset for " + condition + "?";
            case BOTH -> "Are the reported ages at onset for " + condition + " on my " + branch
                + " side relevant to our discussion?";
            case MIXED -> "Which details about the different reports of " + condition + " should I clarify?";
            default -> null;
        };
        return new Review(condition,topic,evidence,question);
    }

    private Topic predict(int[] x) {
        double[] sums = new double[4];
        for (int[][] tree : model.trees) {
            int[] node = tree[0];
            while (node[0] >= 0) node = tree[x[node[0]] <= node[1] ? node[2] : node[3]];
            int total = node[1]+node[2]+node[3]+node[4];
            for (int j=0; j<4; j++) sums[j] += (double) node[j+1]/total;
        }
        int best = 0;
        for (int j=1; j<4; j++) if (sums[j] > sums[best]) best=j;
        if (sums[best]/model.trees.length < model.threshold
            || ((best & 1)!=0 && (x[1]<2 || 2*x[1]<=x[0]))
            || ((best & 2)!=0 && x[5]<2)) return Topic.UNCERTAIN;
        return model.labels.get(best);
    }
}
