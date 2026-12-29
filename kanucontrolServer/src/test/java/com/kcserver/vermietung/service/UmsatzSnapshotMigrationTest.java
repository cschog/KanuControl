package com.kcserver.vermietung.service;
import liquibase.*;
import liquibase.database.DatabaseFactory;
import liquibase.database.jvm.JdbcConnection;
import liquibase.resource.ClassLoaderResourceAccessor;
import org.junit.jupiter.api.Test;
import java.sql.*;
import java.util.UUID;
import static org.junit.jupiter.api.Assertions.*;
class UmsatzSnapshotMigrationTest {
 @Test void snapshotMigrationBewahrtAltbestandUndIstMandantenspezifischRuecknehmbar()throws Exception{
  try(var c=DriverManager.getConnection("jdbc:h2:mem:"+UUID.randomUUID()+";MODE=PostgreSQL")){
   for(String schema:new String[]{"CLUB_A","CLUB_B"}){
    c.createStatement().execute("CREATE SCHEMA "+schema);c.setSchema(schema);
    c.createStatement().execute("CREATE TABLE vermietung_abrechnung(id BIGINT PRIMARY KEY, pdf BYTEA, abrechnungs_jahr INTEGER)");
    c.createStatement().execute("INSERT INTO vermietung_abrechnung VALUES(1,X'AABB',2025)");
    var db=DatabaseFactory.getInstance().findCorrectDatabaseImplementation(new JdbcConnection(c));db.setDefaultSchemaName(schema);db.setLiquibaseSchemaName(schema);
    var lb=new Liquibase("db/changelog/changes/20261229-01-vermietung-umsatz-snapshot.xml",new ClassLoaderResourceAccessor(),db);lb.update(new Contexts(),new LabelExpression());lb.update(new Contexts(),new LabelExpression());
    try(var rs=c.createStatement().executeQuery("SELECT pdf,abrechnungs_jahr,umsatz_betrag FROM vermietung_abrechnung WHERE id=1")){assertTrue(rs.next());assertArrayEquals(new byte[]{(byte)0xAA,(byte)0xBB},rs.getBytes(1));assertEquals(2025,rs.getInt(2));assertNull(rs.getBigDecimal(3));}
    c.createStatement().execute("INSERT INTO vermietung_abrechnung(id,umsatz_betrag) VALUES(2,320.69)");c.commit();
    lb.rollback(1,new Contexts(),new LabelExpression());
    assertThrows(SQLException.class,()->c.createStatement().executeQuery("SELECT umsatz_betrag FROM vermietung_abrechnung"));
    try(var rs=c.createStatement().executeQuery("SELECT count(*) FROM vermietung_abrechnung")){assertTrue(rs.next());assertEquals(2,rs.getInt(1));}
   }
  }
 }
}
