package com.kcserver.vermietung.service;
import com.kcserver.vermietung.entity.*;
import com.kcserver.vermietung.enumtype.*;
import com.kcserver.vermietung.repository.*;
import org.junit.jupiter.api.Test;
import java.util.*;
import java.math.BigDecimal;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;
class VerbrauchskostenErlassenTest {
 @Test void keineZaehlerpruefungUndKeineKostenAuchBeiAltenSnapshots() {
  var b=AbrechnungVorlagenTest.buchung(); b.setVerbrauchskostenErlassen(true);b.setStatus(Buchungsstatus.ABRECHENBAR);b.setVerbrauchsarten("STROM,WASSER");
  var costs=mock(VerbrauchskostenRepository.class);var meters=mock(ZaehlerRepository.class);var readings=mock(ZaehlerstandRepository.class);var saved=mock(BuchungVerbrauchskostenRepository.class);
  var v=new VerbrauchsabrechnungService(costs,meters,readings,saved);
  assertTrue(v.berechneSnapshots(b,List.of()).isEmpty());assertTrue(v.berechneVorschau(b).isEmpty());verifyNoInteractions(costs,meters,readings,saved);
  var old=new BuchungVerbrauchskosten();old.setKosten(new BigDecimal("99"));old.setBezeichnung("Strom");old.setBuchung(b);
  when(saved.findByBuchungIdOrderByIdAsc(b.getId())).thenReturn(List.of(old));
  var f=new BuchungFinanzenService(mock(BuchungRepository.class),mock(BuchungFinanzbewegungRepository.class),saved,v).toDto(b);
  assertEquals(0,f.verbrauchSoll().signum());assertTrue(f.verbrauchVorschauVollstaendig());
  assertEquals(0,f.abrechnungGesamt().compareTo(f.mieteSoll()));
  assertFalse(Abrechnungsbereich.aus(f,List.of(old),1,b).zeilen().stream().anyMatch(z->z.beschreibung().contains("Strom")));
  b.setVerbrauchskostenErlassen(false);
  var regular=new BuchungFinanzenService(mock(BuchungRepository.class),mock(BuchungFinanzbewegungRepository.class),saved,v).toDto(b);
  assertEquals(0,new BigDecimal("99").compareTo(regular.verbrauchSoll()));
 }
 @Test void migrationErhaeltBestehendeBuchungenUndSpeichertAuswahlProMandant() throws Exception {
  try(var c=java.sql.DriverManager.getConnection("jdbc:h2:mem:"+UUID.randomUUID()+";MODE=PostgreSQL")) {
   for(String schema:List.of("CLUB_A","CLUB_B")) {
    c.createStatement().execute("CREATE SCHEMA "+schema);c.setSchema(schema);
    c.createStatement().execute("CREATE TABLE buchung(id BIGINT PRIMARY KEY)");c.createStatement().execute("INSERT INTO buchung VALUES(1)");
    var db=liquibase.database.DatabaseFactory.getInstance().findCorrectDatabaseImplementation(new liquibase.database.jvm.JdbcConnection(c));db.setDefaultSchemaName(schema);
    new liquibase.Liquibase("db/changelog/changes/20261210-02-verbrauchskosten-erlassen.xml",new liquibase.resource.ClassLoaderResourceAccessor(),db).update(new liquibase.Contexts(),new liquibase.LabelExpression());
    try(var rs=c.createStatement().executeQuery("SELECT verbrauchskosten_erlassen FROM buchung")){assertTrue(rs.next());assertFalse(rs.getBoolean(1));}
   }
   c.createStatement().execute("UPDATE CLUB_A.buchung SET verbrauchskosten_erlassen=true");
   try(var rs=c.createStatement().executeQuery("SELECT verbrauchskosten_erlassen FROM CLUB_A.buchung")){assertTrue(rs.next());assertTrue(rs.getBoolean(1));}
   try(var rs=c.createStatement().executeQuery("SELECT verbrauchskosten_erlassen FROM CLUB_B.buchung")){assertTrue(rs.next());assertFalse(rs.getBoolean(1));}
  }
 }
}
