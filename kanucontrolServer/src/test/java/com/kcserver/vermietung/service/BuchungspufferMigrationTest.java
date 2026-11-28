package com.kcserver.vermietung.service;
import liquibase.*;
import liquibase.database.DatabaseFactory;
import liquibase.database.jvm.JdbcConnection;
import liquibase.resource.ClassLoaderResourceAccessor;
import java.sql.*;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
class BuchungspufferMigrationTest {
 @Test void bestehendeBuchungenErhaltenKeineSperreUndRollbackEntferntSpalten()throws Exception{
  try(var c=DriverManager.getConnection("jdbc:h2:mem:"+UUID.randomUUID()+";MODE=PostgreSQL")){
   c.createStatement().execute("CREATE TABLE mietobjekt(id BIGINT PRIMARY KEY)");c.createStatement().execute("CREATE TABLE buchung(id BIGINT PRIMARY KEY)");c.createStatement().execute("INSERT INTO mietobjekt VALUES(7)");c.createStatement().execute("INSERT INTO buchung VALUES(1)");
   var db=DatabaseFactory.getInstance().findCorrectDatabaseImplementation(new JdbcConnection(c));
   var lb=new Liquibase("db/changelog/changes/20261123-02-buchungspuffer.xml",new ClassLoaderResourceAccessor(),db);lb.update(new Contexts(),new LabelExpression());
   try(var rs=c.createStatement().executeQuery("SELECT puffer_vor_stunden,puffer_nach_stunden,puffer_freigabe FROM buchung")){assertTrue(rs.next());assertEquals(0,rs.getInt(1));assertEquals(0,rs.getInt(2));assertNull(rs.getString(3));}
   try(var rs=c.createStatement().executeQuery("SELECT puffer_automatisch,puffer_version FROM mietobjekt")){assertTrue(rs.next());assertFalse(rs.getBoolean(1));assertEquals(0,rs.getLong(2));}
   // Produktionskonfiguration verwendet Standard-Namen: alle Pufferfelder müssen
   // deshalb explizit die durch Liquibase angelegten Spalten referenzieren.
   pruefeEntitySpalten(c,com.kcserver.vermietung.entity.Buchung.class,"buchung");
   pruefeEntitySpalten(c,com.kcserver.vermietung.entity.Mietobjekt.class,"mietobjekt");
   lb.rollback(1,new Contexts(),new LabelExpression());try(var rs=c.createStatement().executeQuery("SELECT id FROM buchung")){assertTrue(rs.next());assertEquals(1,rs.getLong(1));}
  }
 }
 private static void pruefeEntitySpalten(Connection c,Class<?> entity,String tabelle)throws Exception{
  int anzahl=0;
  for(var feld:entity.getDeclaredFields()){
   if(!feld.getName().startsWith("puffer"))continue;
   var spalte=feld.getAnnotation(jakarta.persistence.Column.class);
   assertNotNull(spalte,entity.getSimpleName()+"."+feld.getName());
   assertFalse(spalte.name().isBlank(),"Expliziter SQL-Spaltenname fehlt: "+entity.getSimpleName()+"."+feld.getName());
   try(var rs=c.createStatement().executeQuery("SELECT "+spalte.name()+" FROM "+tabelle)){
    assertTrue(rs.next(),"Migrierter Altbestand fehlt");
   }
   anzahl++;
  }
  assertEquals(tabelle.equals("buchung")?3:4,anzahl);
 }

}
