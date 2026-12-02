package com.kcserver.core.membertransfer;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.*;
import com.kcserver.core.membertransfer.MemberTransferDTOs.Summary;

@Service @RequiredArgsConstructor
public class MemberImportAuditService {
    private final MemberImportAuditRepository repository;
    @Transactional
    public void success(Summary summary) { record(summary, "OK"); }
    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void failure(Summary summary) { record(new Summary(summary.total(), 0, 0, 0, 0, 0, 0, summary.skipped(), summary.errors(), summary.unresolved(), 0, 0, 0, 0), "FAILED"); }
    private void record(Summary s, String status) {
        var audit = new MemberImportAudit(); audit.setStatus(status); audit.setTotal(s.total());
        audit.setCreated(s.created()); audit.setUpdated(s.updated()); audit.setCompleted(s.completed());
        audit.setAssigned(s.newParticipants()); audit.setSkipped(s.skipped()); repository.save(audit);
    }
}
