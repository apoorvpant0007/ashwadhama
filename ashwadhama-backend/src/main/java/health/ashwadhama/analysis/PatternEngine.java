package health.ashwadhama.analysis;

import health.ashwadhama.family.*;
import health.ashwadhama.health.HealthCondition.Category;
import java.util.*;
import org.springframework.stereotype.Component;

@Component
public class PatternEngine {
    public enum Kind { CONDITION, CATEGORY, CARDIOMETABOLIC }
    public enum Tier { LOW, MODERATE, ELEVATED }
    public record Finding(Kind kind, String label, int relatives, Set<Integer> generations,
                          Map<Lineage,Long> byLineage, Tier riskTier, String discussionTopic) {}
    public record Result(int relativesMapped, int relativesWithRecords, Tier riskTier,
                         List<Finding> patterns, String disclaimer) {}
    private record Group(Kind kind, String label) {}
    public static final String DISCLAIMER = "Informational only. Tiers summarize recorded family recurrence. "
        + "They do not predict personal risk or diagnose illness. Missing information can change these counts. "
        + "Discuss this history with a qualified clinician.";

    public Result analyze(FamilyHistory history) {
        Map<Group,Map<UUID,MemberView>> groups = new LinkedHashMap<>();
        Set<UUID> documented = new HashSet<>();
        for (var entry : history.entries()) {
            var person = entry.member();
            if (person.isSubject()) continue;
            documented.add(person.id());
            var condition = entry.record();
            var category = condition.category();
            include(groups,new Group(Kind.CONDITION,condition.conditionName().toLowerCase(Locale.ROOT)),person);
            if (category!=Category.OTHER) include(groups,new Group(Kind.CATEGORY,category.name()),person);
            if (category==Category.CARDIOVASCULAR || category==Category.METABOLIC)
                include(groups,new Group(Kind.CARDIOMETABOLIC,"CARDIOMETABOLIC"),person);
        }
        List<Finding> findings = new ArrayList<>();
        groups.forEach((group, members) -> {
            if (members.size()<2) return;
            Set<Integer> generations = new TreeSet<>();
            var sides = new EnumMap<Lineage,Long>(Lineage.class);
            for (var side: Lineage.values()) sides.put(side,0L);
            for (var m: members.values()) {
                generations.add(m.generation());
                sides.merge(m.lineage(),1L,Long::sum);
            }
            Tier tier = members.size()>=3 && generations.size()>=2 ? Tier.ELEVATED : Tier.MODERATE;
            String topic = switch(group.kind()) {
                case CARDIOMETABOLIC -> "Should we discuss blood pressure, cholesterol or blood sugar screening?";
                case CONDITION -> "Would knowing the ages at diagnosis change our discussion of this condition?";
                case CATEGORY -> "Which details about these related conditions would help us plan preventive care?";
            };
            findings.add(new Finding(group.kind(),group.label(),members.size(),generations,sides,tier,topic));
        });
        findings.sort(Comparator.comparing(Finding::riskTier).reversed()
            .thenComparing(Finding::kind).thenComparing(Finding::label));
        int count = (int) history.people().stream().filter(p -> !p.isSubject()).count();
        return new Result(count,documented.size(),findings.isEmpty()? Tier.LOW : findings.getFirst().riskTier(),
            List.copyOf(findings),DISCLAIMER);
    }

    private static void include(Map<Group,Map<UUID,MemberView>> groups, Group key, MemberView member) {
        groups.computeIfAbsent(key, k -> new HashMap<>()).put(member.id(),member);
    }
}
