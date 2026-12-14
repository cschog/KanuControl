package com.kcserver.vermietung.entity;
import jakarta.persistence.*;
import lombok.*;
/** Only transition metadata, never a cached revenue total. Tenant-local table. */
@Getter @Setter @Entity @Table(name="umsatz_warnstand")
public class UmsatzWarnstand {
 @Id private Integer jahr;
 @Column(nullable=false) private int stufe;
}
