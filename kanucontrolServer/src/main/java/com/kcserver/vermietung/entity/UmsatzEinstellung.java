package com.kcserver.vermietung.entity;
import jakarta.persistence.*;
import lombok.*;
import java.math.BigDecimal;
@Getter @Setter @Entity @Table(name="umsatz_einstellung")
public class UmsatzEinstellung {
 @Id private Integer id=1;
 @Column(nullable=false,precision=12,scale=2) private BigDecimal gelb=new BigDecimal("19000.00");
 @Column(nullable=false,precision=12,scale=2) private BigDecimal rot=new BigDecimal("22000.00");
 @Column(nullable=false,precision=12,scale=2) private BigDecimal maximum=new BigDecimal("25000.00");
 @Column(nullable=false) private boolean warnmails;
 @Column(nullable=false,length=2000) private String empfaenger="";
 @Column(nullable=false,length=2000) private String cc="";
 @Version private long version;
}
