package health.ashwadhama.family;

import jakarta.validation.Valid;
import java.util.*;
import org.springframework.web.bind.annotation.*;
import static org.springframework.http.HttpStatus.*;

@RestController
@RequestMapping("/api/family")
public class FamilyController {
    private final FamilyService family;
    FamilyController(FamilyService family) { this.family = family; }

    @GetMapping("/members")
    public List<MemberView> list(@RequestParam(required=false) Lineage lineage) { return family.list(lineage); }

    @GetMapping("/members/{id}")
    public MemberView get(@PathVariable UUID id) { return family.get(id); }

    @PostMapping("/members") @ResponseStatus(CREATED)
    public MemberView add(@Valid @RequestBody MemberInput input) { return family.write(null,input); }

    @PutMapping("/members/{id}")
    public MemberView update(@PathVariable UUID id,@Valid @RequestBody MemberInput input) {
        return family.write(id,input);
    }

    @DeleteMapping("/members/{id}") @ResponseStatus(NO_CONTENT)
    public void remove(@PathVariable UUID id) { family.delete(id); }

    @GetMapping("/relationships")
    public List<Relationship.View> links() { return family.links(); }

    @PostMapping("/relationships") @ResponseStatus(CREATED)
    public Relationship.View link(@Valid @RequestBody Relationship.Input input) { return family.connect(input); }

    @DeleteMapping("/relationships/{id}") @ResponseStatus(NO_CONTENT)
    public void unlink(@PathVariable UUID id) { family.disconnect(id); }
}
