package com.kcserver.vermietung.entity;
import jakarta.persistence.*;
import lombok.*;
/** One common URL per tenant schema. Object-specific legacy URLs remain read-only evidence. */
@Entity @Table(name="vermietung_hausregeln") @Getter @Setter @NoArgsConstructor
public class VermietungHausregeln {
    @Id private Long id=1L;
    @Version private long version;
    @Column(name="hausregeln_url",length=2048) private String hausregelnUrl;
    @Column(nullable=false) private boolean konflikt;
}
