package com.kcserver.vermietung.service;
import liquibase.*;
import liquibase.database.DatabaseFactory;
import liquibase.database.jvm.JdbcConnection;
import liquibase.resource.ClassLoaderResourceAccessor;
import org.junit.jupiter.api.Test;
import java.sql.*;
import java.util.UUID;
import static org.junit.jupiter.api.Assertions.*;
class UmsatzMigrationTest {
 @Test void defaultsFremdschluesselMandantentrennungUndRollback()throws Exception{
  try(var c=DriverManager.getConnection("jdbc:h2:mem:"+UUID.randomUUID()+";MODE=PostgreSQL")){
   for(String schema:new String[]{"CLUB_A","CLUB_B"}){
    c.createStatement().execute("CREATE SCHEMA "+schema);c.setSchema(schema);c.createStatement().execute("CREATE TABLE buchung(id BIGINT PRIMARY KEY)");c.createStatement().execute("INSERT INTO buchung VALUES(1)");
    var db=DatabaseFactory.getInstance().findCorrectDatabaseImplementation(new JdbcConnection(c));db.setDefaultSchemaName(schema);var lb=new Liquibase("db/changelog/changes/20261210-01-umsatzueberwachung.xml",new ClassLoaderResourceAccessor(),db);lb.update(new Contexts(),new LabelExpression());
    try(var rs=c.createStatement().executeQuery("SELECT gelb,rot,maximum,warnmails FROM umsatz_einstellung WHERE id=1")){assertTrue(rs.next());assertEquals(19000,rs.getInt(1));assertEquals(22000,rs.getInt(2));assertEquals(25000,rs.getInt(3));assertFalse(rs.getBoolean(4));}
    c.createStatement().execute("INSERT INTO umsatz_planung(buchung_id,jahr,verbrauch_schaetzung,created_at) VALUES(1,0,100,CURRENT_TIMESTAMP)");
    assertThrows(SQLException.class,()->c.createStatement().execute("INSERT INTO umsatz_planung(buchung_id,jahr,created_at) VALUES(1,0,CURRENT_TIMESTAMP)"));
    c.createStatement().execute("INSERT INTO umsatz_warnstand(jahr,stufe) VALUES(2026,1)");
    if(schema.equals("CLUB_B")){try(var rs=c.createStatement().executeQuery("SELECT gelb FROM CLUB_A.umsatz_einstellung")){assertTrue(rs.next());assertEquals(12345,rs.getInt(1));}}
    c.createStatement().execute("UPDATE umsatz_einstellung SET gelb=12345");
    c.createStatement().execute("DELETE FROM buchung WHERE id=1");try(var rs=c.createStatement().executeQuery("SELECT COUNT(*) FROM umsatz_planung")){assertTrue(rs.next());assertEquals(0,rs.getInt(1));}
   }
   c.setSchema("CLUB_A");var db=DatabaseFactory.getInstance().findCorrectDatabaseImplementation(new JdbcConnection(c));db.setDefaultSchemaName("CLUB_A");var lb=new Liquibase("db/changelog/changes/20261210-01-umsatzueberwachung.xml",new ClassLoaderResourceAccessor(),db);lb.rollback(1,new Contexts(),new LabelExpression());
   assertThrows(SQLException.class,()->c.createStatement().executeQuery("SELECT * FROM umsatz_einstellung"));
   try(var rs=c.createStatement().executeQuery("SELECT maximum FROM CLUB_B.umsatz_einstellung")){assertTrue(rs.next());assertEquals(25000,rs.getInt(1));}
  }
 }
}
