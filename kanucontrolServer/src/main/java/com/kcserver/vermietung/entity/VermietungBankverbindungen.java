package com.kcserver.vermietung.entity;

import jakarta.persistence.*;
import lombok.*;

/** One pair of rental accounts per tenant schema. */
@Entity @Table(name="vermietung_bankverbindungen") @Getter @Setter @NoArgsConstructor
public class VermietungBankverbindungen {
    @PrePersist @PreUpdate
    private void formatIbans() {
        bankverbindungPrimaer = Bankverbindung.normalisiert(bankverbindungPrimaer);
        bankverbindungAlternativ = Bankverbindung.normalisiert(bankverbindungAlternativ);
    }
    @Id private Long id=1L;
    @Version private long version;
    @Column(name="primaer_konflikt",nullable=false) private boolean primaerKonflikt;
    @Column(name="alternativ_konflikt",nullable=false) private boolean alternativKonflikt;
    @Embedded
    @AttributeOverrides({
        @AttributeOverride(name="kontoinhaber",column=@Column(name="bank_primaer_kontoinhaber",length=255)),
        @AttributeOverride(name="bankName",column=@Column(name="bank_primaer_name",length=255)),
        @AttributeOverride(name="iban",column=@Column(name="bank_primaer_iban",length=42)),
        @AttributeOverride(name="bic",column=@Column(name="bank_primaer_bic",length=11))
    })
    private Bankverbindung bankverbindungPrimaer;
    @Embedded
    @AttributeOverrides({
        @AttributeOverride(name="kontoinhaber",column=@Column(name="bank_alternativ_kontoinhaber",length=255)),
        @AttributeOverride(name="bankName",column=@Column(name="bank_alternativ_name",length=255)),
        @AttributeOverride(name="iban",column=@Column(name="bank_alternativ_iban",length=42)),
        @AttributeOverride(name="bic",column=@Column(name="bank_alternativ_bic",length=11))
    })
    private Bankverbindung bankverbindungAlternativ;
}
