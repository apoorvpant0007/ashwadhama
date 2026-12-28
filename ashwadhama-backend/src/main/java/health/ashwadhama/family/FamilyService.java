package health.ashwadhama.family;

import health.ashwadhama.common.exception.ResourceNotFoundException;
import health.ashwadhama.user.CurrentUser;
import java.util.*;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;
import static org.springframework.http.HttpStatus.*;

@Service
@Transactional(readOnly=true)
public class FamilyService {
    private final MemberRepository members;
    private final RelationshipRepository relationships;
    private final CurrentUser user;

    FamilyService(MemberRepository members, RelationshipRepository relationships, CurrentUser user) {
        this.members = members;
        this.relationships = relationships;
        this.user = user;
    }

    public List<MemberView> list(Lineage side) {
        return members.findByOwnerIdOrderByGenerationAscNameAscIdAsc(user.id()).stream()
            .filter(m -> side == null || m.lineage == side).map(FamilyMember::view).toList();
    }

    private FamilyMember entity(UUID id) {
        return members.findByOwnerIdAndId(user.id(),id)
            .orElseThrow(() -> new ResourceNotFoundException("Member not found"));
    }

    public MemberView get(UUID id) { return entity(id).view(); }

    @Transactional
    public MemberView write(UUID id, MemberInput input) {
        UUID owner = user.lock();
        FamilyMember m = id==null ? new FamilyMember(owner) : entity(id);
        m.apply(input);
        boolean self = Set.of("self","you").contains(m.relation.toLowerCase(Locale.ROOT));
        if (self && (m.lineage!=Lineage.SELF || m.generation!=3))
            throw new ResponseStatusException(BAD_REQUEST,"The profile owner belongs in generation 3 with SELF lineage");
        if (self && list(null).stream().anyMatch(p -> p.isSubject() && !p.id().equals(id)))
            throw new ResponseStatusException(CONFLICT,"Only one profile owner is allowed");
        if (id!=null) {
            for (Relationship r: relationships.findByOwnerIdOrderById(owner)) {
                if (r.fromId.equals(id) || r.toId.equals(id)) validate(r);
            }
        }
        return members.save(m).view();
    }

    @Transactional
    public void delete(UUID id) {
        user.lock();
        members.delete(entity(id));
    }

    public List<Relationship.View> links() {
        return relationships.findByOwnerIdOrderById(user.id()).stream().map(Relationship::view).toList();
    }

    private void validate(Relationship link) {
        FamilyMember a = entity(link.fromId);
        FamilyMember b = entity(link.toId);
        if (a.id.equals(b.id)) throw new ResponseStatusException(BAD_REQUEST,"Choose two different members");
        boolean parent = link.kind == Relationship.Kind.PARENT;
        if (b.generation != a.generation + (parent ? 1 : 0))
            throw new ResponseStatusException(CONFLICT,"Parent links advance one generation. Siblings and spouses share one.");
        if (parent && a.birthDate!=null && b.birthDate!=null && !a.birthDate.isBefore(b.birthDate))
            throw new ResponseStatusException(CONFLICT,"Parent birth date must precede child birth date");
    }

    @Transactional
    public Relationship.View connect(Relationship.Input input) {
        var link = new Relationship(user.lock(),input);
        validate(link);
        return relationships.saveAndFlush(link).view();
    }

    @Transactional
    public void disconnect(UUID id) {
        relationships.delete(relationships.findByOwnerIdAndId(user.lock(),id)
            .orElseThrow(() -> new ResourceNotFoundException("Relationship not found")));
    }
}
