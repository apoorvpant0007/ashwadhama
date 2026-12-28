package health.ashwadhama.health;

import health.ashwadhama.family.Lineage;
import jakarta.validation.Valid;
import java.util.*;
import org.springframework.web.bind.annotation.*;
import static org.springframework.http.HttpStatus.*;

@RestController
@RequestMapping("/api")
public class HistoryController {
    private static final String RECORDS = "/family/members/{memberId}/records";
    private final HistoryService history;
    HistoryController(HistoryService history) { this.history = history; }

    @GetMapping({RECORDS,"/health/records"})
    public List<RecordView> list(@PathVariable(required=false) UUID memberId,
        @RequestParam(required=false) HealthCondition.Category category,
        @RequestParam(required=false) Lineage lineage) {
        return history.list(memberId,category,lineage);
    }

    @GetMapping(RECORDS+"/{id}")
    public RecordView get(@PathVariable UUID memberId, @PathVariable UUID id) {
        return history.get(memberId,id);
    }

    @PostMapping(RECORDS) @ResponseStatus(CREATED)
    public RecordView add(@PathVariable UUID memberId, @Valid @RequestBody RecordInput input) {
        return history.write(memberId,null,input);
    }

    @PutMapping(RECORDS+"/{id}")
    public RecordView update(@PathVariable UUID memberId, @PathVariable UUID id,
                             @Valid @RequestBody RecordInput input) {
        return history.write(memberId,id,input);
    }

    @DeleteMapping(RECORDS+"/{id}") @ResponseStatus(NO_CONTENT)
    public void delete(@PathVariable UUID memberId,@PathVariable UUID id) {
        history.delete(memberId,id);
    }
}
