package com.kcserver.vermietung.service;
import liquibase.*;
import liquibase.database.DatabaseFactory;
import liquibase.database.jvm.JdbcConnection;
import liquibase.resource.ClassLoaderResourceAccessor;
import java.sql.*;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
class KautionsbehandlungMigrationTest {
 @Test void migrationErhaeltAltbestandUndTenantTrennung()throws Exception{
  try(var c=DriverManager.getConnection("jdbc:h2:mem:"+UUID.randomUUID()+";MODE=PostgreSQL")){
   for(String tenant:new String[]{"ekc","anderer"}){
    c.createStatement().execute("CREATE SCHEMA "+tenant);c.setSchema(tenant.toUpperCase());
    c.createStatement().execute("CREATE TABLE buchung(id BIGINT PRIMARY KEY)");c.createStatement().execute("INSERT INTO buchung VALUES(1)");
    c.createStatement().execute("CREATE TABLE buchung_finanzbewegung(id BIGINT, betrag DECIMAL(12,2))");c.createStatement().execute("INSERT INTO buchung_finanzbewegung VALUES(1,200.00)");
    var db=DatabaseFactory.getInstance().findCorrectDatabaseImplementation(new JdbcConnection(c));db.setDefaultSchemaName(tenant.toUpperCase());
    var lb=new Liquibase("db/changelog/changes/20261125-01-kautionsbehandlung.xml",new ClassLoaderResourceAccessor(),db);lb.update(new Contexts(),new LabelExpression());
    try(var rs=c.createStatement().executeQuery("SELECT kaution_behandlung,kaution_einbehalt_betrag,kaution_einbehalt_grund FROM buchung")){assertTrue(rs.next());for(int i=1;i<=3;i++)assertNull(rs.getObject(i));}
    try(var rs=c.createStatement().executeQuery("SELECT betrag FROM buchung_finanzbewegung")){assertTrue(rs.next());assertEquals(new java.math.BigDecimal("200.00"),rs.getBigDecimal(1));}
    lb.rollback(1,new Contexts(),new LabelExpression());try(var rs=c.createStatement().executeQuery("SELECT id FROM buchung")){assertTrue(rs.next());}
   }
  }
 }
}
