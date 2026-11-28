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
class FlexibleVermietungMigrationPostgresTest {
 @Test void migriertZweiMandantenOhneDatenverlustUndVerhindertDoppelteJahre()throws Exception {
  String suffix=UUID.randomUUID().toString().replace("-","");String a="ekc_flexible_"+suffix,b="abc_flexible_"+suffix;
  try(var c=DriverManager.getConnection(System.getenv("KC_FLEXIBLE_TEST_PG"))){
   try{
    for(String schema:List.of(a,b)){
     var s=c.createStatement();s.execute("CREATE SCHEMA "+schema);s.execute("SET search_path TO "+schema);
     s.execute("CREATE TABLE mietobjekt(id BIGINT PRIMARY KEY);CREATE TABLE person(id BIGINT PRIMARY KEY);CREATE TABLE verein(id BIGINT PRIMARY KEY);CREATE TABLE mietbereich(id BIGINT PRIMARY KEY,mietobjekt_id BIGINT);CREATE TABLE zaehler(id BIGINT PRIMARY KEY,verbrauchsart VARCHAR(20));CREATE TABLE mietbereich_zaehler(mietbereich_id BIGINT,zaehler_id BIGINT);CREATE TABLE verbrauchskosten(mietobjekt_id BIGINT,verbrauchsart VARCHAR(20));CREATE TABLE buchung(id BIGINT PRIMARY KEY,mietobjekt_id BIGINT);CREATE TABLE buchung_mietbereich(buchung_id BIGINT,mietbereich_id BIGINT);CREATE TABLE buchung_verbrauchskosten(buchung_id BIGINT,verbrauchsart VARCHAR(20))");
     s.execute("INSERT INTO mietobjekt VALUES(1),(2);INSERT INTO person VALUES(1);INSERT INTO mietbereich VALUES(1,1),(2,2);INSERT INTO verbrauchskosten VALUES(1,'GAS'),(1,'STROM');INSERT INTO zaehler VALUES(1,'WASSER');INSERT INTO mietbereich_zaehler VALUES(1,1);INSERT INTO buchung VALUES(1,1),(2,2);INSERT INTO buchung_verbrauchskosten VALUES(2,'GAS')");
     var db=DatabaseFactory.getInstance().findCorrectDatabaseImplementation(new JdbcConnection(c));db.setDefaultSchemaName(schema);db.setLiquibaseSchemaName(schema);
     var lb=new Liquibase("db/changelog/changes/20261120-01-flexible-vermietung.xml",new ClassLoaderResourceAccessor(),db);lb.update(new Contexts());lb.update(new Contexts());c.setAutoCommit(true);
     try(var rs=s.executeQuery("SELECT verbrauchsarten,kaution_aktiv,anzahlung_aktiv,wiederkehrend_erlaubt FROM mietobjekt WHERE id=1")){assertTrue(rs.next());assertEquals("GAS,STROM,WASSER",rs.getString(1));assertTrue(rs.getBoolean(2));assertTrue(rs.getBoolean(3));assertFalse(rs.getBoolean(4));}
     try(var rs=s.executeQuery("SELECT verbrauchsarten FROM mietobjekt WHERE id=2")){assertTrue(rs.next());assertEquals("",rs.getString(1));}
     try(var rs=s.executeQuery("SELECT verbrauchsarten FROM buchung WHERE id=2")){assertTrue(rs.next());assertEquals("GAS",rs.getString(1));}
     s.execute("INSERT INTO mietverhaeltnis(id,mietobjekt_id,mieter_id,beginn,wiederkehrend,created_at) VALUES(1,2,1,'2027-01-01',true,now())");
     s.execute("INSERT INTO buchung(id,mietobjekt_id,mietjahr,mietverhaeltnis_id) VALUES(3,2,2027,1)");
     assertThrows(SQLException.class,()->s.execute("INSERT INTO buchung(id,mietobjekt_id,mietjahr,mietverhaeltnis_id) VALUES(4,2,2027,1)"));
     s.execute("INSERT INTO buchung(id,mietobjekt_id,mietjahr,mietverhaeltnis_id) VALUES(5,2,2028,1)");
     assertThrows(SQLException.class,()->s.execute("INSERT INTO mietverhaeltnis(id,mietobjekt_id,mieter_id,beginn,wiederkehrend,created_at) VALUES(2,999,1,'2027-01-01',true,now())"));
    }
    c.createStatement().execute("UPDATE "+a+".mietobjekt SET verbrauchsarten='' WHERE id=1");
    try(var rs=c.createStatement().executeQuery("SELECT verbrauchsarten FROM "+b+".mietobjekt WHERE id=1")){rs.next();assertEquals("GAS,STROM,WASSER",rs.getString(1));}
    try(var rs=c.createStatement().executeQuery("SELECT count(*) FROM "+a+".buchung")){rs.next();assertEquals(4,rs.getInt(1));}
   }finally{c.setAutoCommit(true);c.createStatement().execute("DROP SCHEMA IF EXISTS "+a+" CASCADE;DROP SCHEMA IF EXISTS "+b+" CASCADE");}
  }
 }
}
