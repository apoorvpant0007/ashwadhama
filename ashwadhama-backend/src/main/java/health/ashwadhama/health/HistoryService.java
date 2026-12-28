package health.ashwadhama.health;

import health.ashwadhama.common.exception.ResourceNotFoundException;
import health.ashwadhama.family.*;
import health.ashwadhama.user.CurrentUser;
import java.time.LocalDate;
import java.util.*;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;
import static org.springframework.http.HttpStatus.*;

@Service
@Transactional(readOnly=true)
public class HistoryService {
    private final MedicalRecordRepository records;
    private final FamilyService family;
    private final CurrentUser user;

    HistoryService(MedicalRecordRepository records, FamilyService family, CurrentUser user) {
        this.records = records;
        this.family = family;
        this.user = user;
    }

    public List<RecordView> list(UUID member, HealthCondition.Category category, Lineage lineage) {
        if (member!=null) family.get(member);
        return records.search(user.id(),member,category,lineage).stream().map(MedicalRecord::view).toList();
    }

    private MedicalRecord owned(UUID member, UUID id) {
        return records.findByOwnerIdAndMemberIdAndId(user.id(),member,id)
            .orElseThrow(() -> new ResourceNotFoundException("Record not found"));
    }

    public RecordView get(UUID member, UUID id) { return owned(member,id).view(); }

    @Transactional
    public RecordView write(UUID member, UUID id, RecordInput in) {
        UUID owner = user.lock();
        var p = family.get(member);
        if (p.birthDate()!=null && in.onsetAge()!=null &&
            p.birthDate().plusYears(in.onsetAge()).isAfter(LocalDate.now())) {
            throw new ResponseStatusException(BAD_REQUEST,"Onset age is later than the current age");
        }
        var r = id==null ? new MedicalRecord(owner,member) : owned(member,id);
        r.apply(in);
        return records.saveAndFlush(r).view();
    }

    @Transactional
    public void delete(UUID member, UUID id) {
        user.lock();
        records.delete(owned(member,id));
    }
}
