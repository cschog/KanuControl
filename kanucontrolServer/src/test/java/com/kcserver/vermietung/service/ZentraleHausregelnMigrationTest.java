package com.kcserver.vermietung.service;
import liquibase.*;
import liquibase.database.DatabaseFactory;
import liquibase.database.jvm.JdbcConnection;
import liquibase.resource.ClassLoaderResourceAccessor;
import org.junit.jupiter.api.Test;
import java.sql.*;
import java.util.*;
import static org.junit.jupiter.api.Assertions.*;
class ZentraleHausregelnMigrationTest {
 @Test void migrationUebernimmtEindeutigeUrlUndBewahrtKonflikteUndHistorieJeMandant() throws Exception {
  try(var c=DriverManager.getConnection("jdbc:h2:mem:hausregeln_"+UUID.randomUUID()+";MODE=PostgreSQL;DB_CLOSE_DELAY=-1")){
   var s=c.createStatement();
   for(var schema:List.of("EKC","ABC","LEER")){
    s.execute("CREATE SCHEMA "+schema);s.execute("SET SCHEMA "+schema);
    s.execute("CREATE TABLE homepage_anbindung(mietobjekt_id BIGINT,hausregeln_url VARCHAR(2048))");
    s.execute("CREATE TABLE historische_pdf(id BIGINT,pdf BYTEA)");s.execute("INSERT INTO historische_pdf VALUES(1,X'AABBCC')");
    if(!schema.equals("LEER"))s.execute("INSERT INTO homepage_anbindung VALUES(1,' https://verein.de/regeln '),(2,'"+(schema.equals("EKC")?"https://verein.de/regeln":"https://anderer.de/regeln")+"'),(3,NULL)");
    var db=DatabaseFactory.getInstance().findCorrectDatabaseImplementation(new JdbcConnection(c));db.setDefaultSchemaName(schema);db.setLiquibaseSchemaName(schema);
    var lb=new Liquibase("db/changelog/changes/20261120-04-zentrale-hausregeln.xml",new ClassLoaderResourceAccessor(),db);lb.update(new Contexts());lb.update(new Contexts());
    try(var rs=s.executeQuery("SELECT hausregeln_url,konflikt FROM vermietung_hausregeln")){assertTrue(rs.next());assertEquals(schema.equals("EKC")?"https://verein.de/regeln":null,rs.getString(1));assertEquals(schema.equals("ABC"),rs.getBoolean(2));assertFalse(rs.next());}
    try(var rs=s.executeQuery("SELECT pdf FROM historische_pdf")){rs.next();assertArrayEquals(new byte[]{(byte)0xAA,(byte)0xBB,(byte)0xCC},rs.getBytes(1));}
    if(!schema.equals("LEER"))try(var rs=s.executeQuery("SELECT hausregeln_url FROM homepage_anbindung WHERE mietobjekt_id=1")){rs.next();assertEquals(" https://verein.de/regeln ",rs.getString(1));}
    assertThrows(SQLException.class,()->s.execute("INSERT INTO vermietung_hausregeln(id) VALUES(2)"));
   }
   s.execute("UPDATE EKC.vermietung_hausregeln SET hausregeln_url='https://neu.de/regeln'");
   try(var rs=s.executeQuery("SELECT hausregeln_url FROM ABC.vermietung_hausregeln")){rs.next();assertNull(rs.getString(1));}
  }
 }
}
