package com.kcserver.vermietung.service;
import com.kcserver.vermietung.dto.*;
import com.kcserver.vermietung.enumtype.*;
import org.junit.jupiter.api.Test;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import static org.junit.jupiter.api.Assertions.*;
class OffeneJahressaldenTest {
 final LocalDate today=LocalDate.of(2026,12,10);
 FinanzbewegungDTO move(int year,String amount,Finanzkategorie cat,Finanzbewegungsart art){return new FinanzbewegungDTO((long)year,cat,art,new BigDecimal(amount),LocalDate.of(year,3,1),null);}
 BuchungFinanzenDTO dto(List<FinanzbewegungDTO> history){
  var z=BigDecimal.ZERO;
  return new BuchungFinanzenDTO(1L,"2024-058","","",Buchungsquelle.DIREKT,"BESTAETIGT",LocalDate.of(2024,1,1),LocalDate.of(3000,12,31),true,z,z,List.of(),z,new BigDecimal("100"),z,true,history,List.of(),z,z,1L).mitJahresstand(2026,true);
 }
 @Test void nenntOffeneJahreGetrenntOhneUebertrag(){
  var f=dto(List.of(move(2024,"100",Finanzkategorie.MIETE,Finanzbewegungsart.EINGANG)));
  var result=f.offeneJahressalden(today);assertEquals(List.of(2025,2026),result.stream().map(BuchungFinanzenDTO.Jahressaldo::jahr).toList());
  assertTrue(result.stream().allMatch(j->j.saldo().compareTo(new BigDecimal("100"))==0));assertEquals(0,new BigDecimal("100").compareTo(f.saldo()));
 }
 @Test void bezahltesAktuellesJahrVerdecktKeinOffenesVorjahr(){
  var f=dto(List.of(move(2024,"100",Finanzkategorie.MIETE,Finanzbewegungsart.EINGANG),move(2026,"100",Finanzkategorie.MIETE,Finanzbewegungsart.EINGANG)));
  assertEquals(0,f.saldo().signum());assertEquals(List.of(2025),f.offeneJahressalden(today).stream().map(BuchungFinanzenDTO.Jahressaldo::jahr).toList());
 }
 @Test void teilzahlungenRueckzahlungenUndUeberzahlungWerdenJeJahrVerrechnet(){
  var f=dto(List.of(move(2024,"150",Finanzkategorie.MIETE,Finanzbewegungsart.EINGANG),move(2025,"80",Finanzkategorie.ANZAHLUNG,Finanzbewegungsart.EINGANG),move(2025,"20",Finanzkategorie.MIETE,Finanzbewegungsart.RUECKZAHLUNG),move(2026,"500",Finanzkategorie.KAUTION,Finanzbewegungsart.EINGANG)));
  var result=f.offeneJahressalden(today);assertEquals(List.of(new BigDecimal("-50.00"),new BigDecimal("40.00"),new BigDecimal("100.00")),result.stream().map(BuchungFinanzenDTO.Jahressaldo::saldo).toList());
 }
 @Test void keineZukuenftigenJahreUndKeineZusatzlisteOhneJahresmiete(){
  var f=dto(List.of());assertEquals(List.of(2024,2025,2026),f.offeneJahressalden(today).stream().map(BuchungFinanzenDTO.Jahressaldo::jahr).toList());
  assertTrue(f.offeneJahressalden(LocalDate.of(2023,12,31)).isEmpty());assertTrue(f.mitStatus("STORNIERT").offeneJahressalden(today).isEmpty());
 }
 @Test void jahresangabenWerdenAlsJsonAusgeliefert()throws Exception{
  var json=new com.fasterxml.jackson.databind.ObjectMapper().findAndRegisterModules().valueToTree(dto(List.of()));
  assertTrue(json.get("offeneJahressalden").isArray());assertTrue(json.get("offeneJahressalden").get(0).has("jahr"));assertTrue(json.get("offeneJahressalden").get(0).has("saldo"));
 }
}
