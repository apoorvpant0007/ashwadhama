package health.ashwadhama.analysis;

import health.ashwadhama.family.MemberView;
import health.ashwadhama.health.RecordView;
import java.util.*;
import java.util.stream.Collectors;

public record FamilyHistory(List<MemberView> people, List<Entry> entries) {
    public record Entry(MemberView member, RecordView record) {}

    public static FamilyHistory of(List<MemberView> people, List<RecordView> records) {
        var index = people.stream().collect(Collectors.toMap(MemberView::id, m -> m));
        return new FamilyHistory(people, records.stream()
            .map(r -> new Entry(Objects.requireNonNull(index.get(r.memberId())), r)).toList());
    }
}
