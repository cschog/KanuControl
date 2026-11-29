package com.kcserver.kjfp.entity;

import com.kcserver.core.audit.Auditable;
import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

@Entity
@Table(name = "veranstaltung_programm")
@Getter
@Setter
public class VeranstaltungProgramm extends Auditable {
    @Id
    @Column(name = "veranstaltung_id", nullable = false)
    private Long veranstaltungId;
    @Column(nullable = false, length = 255)
    private String dateiname;
    @Column(nullable = false)
    private long dateigroesse;
    @Column(nullable = false)
    private int seiten;
    @Column(nullable = false, length = 36)
    private String version;
    @JdbcTypeCode(SqlTypes.VARBINARY)
    @Column(nullable = false)
    private byte[] inhalt;
}
