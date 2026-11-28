package com.kcserver.vermietung.service;
import org.junit.jupiter.api.*;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import liquibase.*;
import liquibase.database.DatabaseFactory;
import liquibase.database.jvm.JdbcConnection;
import liquibase.resource.ClassLoaderResourceAccessor;
import java.sql.*;
import java.util.*;
import static org.junit.jupiter.api.Assertions.*;
@EnabledIfEnvironmentVariable(named="KC_FLEXIBLE_TEST_PG",matches="jdbc:postgresql://127\\.0\\.0\\.1:55449/postgres\\?user=kc_flexible_test")
class ZentraleBankverbindungenMigrationPostgresTest {
 @Test void vereinheitlichtNurEindeutigeKontenUndErhaeltKonflikteAuswahlUndPdfJeMandant()throws Exception {
  String suffix=UUID.randomUUID().toString().replace("-","");String a="ekc_bank_"+suffix,b="abc_bank_"+suffix;
  try(var c=DriverManager.getConnection(System.getenv("KC_FLEXIBLE_TEST_PG"))){
   try{
    for(String schema:List.of(a,b)){
     var s=c.createStatement();s.execute("CREATE SCHEMA "+schema);s.execute("SET search_path TO "+schema);
     s.execute("CREATE TABLE mietobjekt(id BIGINT PRIMARY KEY, bank_primaer_kontoinhaber VARCHAR(255),bank_primaer_name VARCHAR(255),bank_primaer_iban VARCHAR(34),bank_primaer_bic VARCHAR(11),bank_alternativ_kontoinhaber VARCHAR(255),bank_alternativ_name VARCHAR(255),bank_alternativ_iban VARCHAR(34),bank_alternativ_bic VARCHAR(11));CREATE TABLE buchung(id BIGINT PRIMARY KEY,bankverbindung_auswahl VARCHAR(20));CREATE TABLE historische_pdf(id BIGINT PRIMARY KEY,pdf BYTEA)");
     s.execute("INSERT INTO mietobjekt(id,bank_primaer_kontoinhaber,bank_primaer_name,bank_primaer_iban,bank_primaer_bic) VALUES(1,' Verein ',' Bank ','de89 3704 0044 0532 0130 00','cobadeffxxx'),(2,'Verein','Bank','"+(schema.equals(a)?"DE89370400440532013000":"DE12500105170648489890")+"','COBADEFFXXX'),(3,NULL,NULL,NULL,NULL)");
     s.execute("UPDATE mietobjekt SET bank_alternativ_iban='DE12500105170648489890' WHERE id IN (1,2);INSERT INTO buchung VALUES(1,'PRIMAER'),(2,'ALTERNATIV');INSERT INTO historische_pdf VALUES(1,decode('aabbcc','hex'))");
     var db=DatabaseFactory.getInstance().findCorrectDatabaseImplementation(new JdbcConnection(c));db.setDefaultSchemaName(schema);db.setLiquibaseSchemaName(schema);
     var lb=new Liquibase("db/changelog/changes/20261120-02-zentrale-bankverbindungen.xml",new ClassLoaderResourceAccessor(),db);lb.update(new Contexts());lb.update(new Contexts());c.setAutoCommit(true);
     try(var rs=s.executeQuery("SELECT bank_primaer_iban,primaer_konflikt,bank_alternativ_iban,alternativ_konflikt FROM vermietung_bankverbindungen WHERE id=1")){assertTrue(rs.next());assertEquals(schema.equals(b),rs.getBoolean(2));if(schema.equals(a))assertEquals("DE89370400440532013000",rs.getString(1));else assertNull(rs.getString(1));assertEquals("DE12500105170648489890",rs.getString(3));assertFalse(rs.getBoolean(4));}
     try(var rs=s.executeQuery("SELECT count(*) FROM mietobjekt WHERE bank_einstellungen_id=1")){rs.next();assertEquals(3,rs.getInt(1));}
     try(var rs=s.executeQuery("SELECT bank_primaer_iban FROM mietobjekt WHERE id=1")){rs.next();assertEquals("de89 3704 0044 0532 0130 00",rs.getString(1));}
     try(var rs=s.executeQuery("SELECT bankverbindung_auswahl FROM buchung WHERE id=2")){rs.next();assertEquals("ALTERNATIV",rs.getString(1));}
     try(var rs=s.executeQuery("SELECT encode(pdf,'hex') FROM historische_pdf WHERE id=1")){rs.next();assertEquals("aabbcc",rs.getString(1));}
     s.execute("INSERT INTO mietobjekt(id) VALUES(4)");
     assertThrows(SQLException.class,()->s.execute("INSERT INTO vermietung_bankverbindungen(id) VALUES(2)"));
     assertThrows(SQLException.class,()->s.execute("UPDATE mietobjekt SET bank_einstellungen_id=2 WHERE id=4"));
     assertThrows(SQLException.class,()->s.execute("DELETE FROM vermietung_bankverbindungen WHERE id=1"));
    }
    c.createStatement().execute("UPDATE "+a+".vermietung_bankverbindungen SET bank_alternativ_iban='NEU' WHERE id=1");
    try(var rs=c.createStatement().executeQuery("SELECT bank_alternativ_iban FROM "+b+".vermietung_bankverbindungen WHERE id=1")){rs.next();assertEquals("DE12500105170648489890",rs.getString(1));}
   }finally{c.setAutoCommit(true);c.createStatement().execute("DROP SCHEMA IF EXISTS "+a+" CASCADE;DROP SCHEMA IF EXISTS "+b+" CASCADE");}
  }
 }
}
