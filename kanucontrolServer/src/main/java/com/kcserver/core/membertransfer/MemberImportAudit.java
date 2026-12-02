package com.kcserver.core.membertransfer;

import com.kcserver.core.audit.Auditable;
import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;

/** Tenant-local import metadata only; contains no imported personal fields. */
@Entity @Table(name = "member_import_audit") @Getter @Setter
public class MemberImportAudit extends Auditable {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY) private Long id;
    @Column(nullable = false) private String status;
    @Column(nullable = false) private int total;
    @Column(nullable = false) private int created;
    @Column(nullable = false) private int updated;
    @Column(nullable = false) private int completed;
    @Column(nullable = false) private int assigned;
    @Column(nullable = false) private int skipped;
}
