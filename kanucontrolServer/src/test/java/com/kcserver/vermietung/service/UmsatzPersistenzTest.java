package com.kcserver.vermietung.service;

import com.kcserver.vermietung.entity.*;
import liquibase.*;
import liquibase.database.DatabaseFactory;
import liquibase.database.jvm.JdbcConnection;
import liquibase.resource.ClassLoaderResourceAccessor;
import org.hibernate.cfg.Configuration;
import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;
import java.math.BigDecimal;
import java.sql.DriverManager;
import java.time.*;
import java.util.List;
import java.util.UUID;
import static org.junit.jupiter.api.Assertions.*;

/** Validate every revenue entity against Liquibase, with production's standard naming strategy. */
class UmsatzPersistenzTest {
 @Test void alleEntitiesPassenZurMigrationUndSpeichernPlanungenInGetrenntenMandanten() throws Exception {
  String url="jdbc:h2:mem:"+UUID.randomUUID()+";MODE=PostgreSQL;DB_CLOSE_DELAY=-1";
  try(var c=DriverManager.getConnection(url)) {
   for(String schema:List.of("CLUB_A","CLUB_B")) {
    c.createStatement().execute("CREATE SCHEMA "+schema);c.setSchema(schema);
    c.createStatement().execute("CREATE TABLE buchung(id BIGINT PRIMARY KEY)");
    c.createStatement().execute("INSERT INTO buchung VALUES(1)");
    var db=DatabaseFactory.getInstance().findCorrectDatabaseImplementation(new JdbcConnection(c));
    db.setDefaultSchemaName(schema);
    new Liquibase("db/changelog/changes/20261210-01-umsatzueberwachung.xml",new ClassLoaderResourceAccessor(),db).update(new Contexts(),new LabelExpression());
   }
  }
  for(String schema:List.of("CLUB_A","CLUB_B")) {
   BigDecimal expected=new BigDecimal(schema.equals("CLUB_A")?"123.45":"234.56");
   try(var factory=new Configuration().addAnnotatedClass(UmsatzEinstellung.class).addAnnotatedClass(UmsatzPlanung.class)
     .addAnnotatedClass(UmsatzZusatz.class).addAnnotatedClass(UmsatzWarnstand.class)
     .setProperty("hibernate.connection.url",url).setProperty("hibernate.default_schema",schema)
     .setProperty("hibernate.hbm2ddl.auto","validate").buildSessionFactory()) {
    Long planId;
    try(var session=factory.openSession()) {
     var tx=session.beginTransaction();
     assertEquals(1,session.createQuery("from UmsatzEinstellung",UmsatzEinstellung.class).getResultList().size());
     // Same full-entity query as UmsatzService.get(), even when no plans have been entered yet.
     assertTrue(session.createQuery("from UmsatzPlanung",UmsatzPlanung.class).getResultList().isEmpty());
     var plan=new UmsatzPlanung();plan.setBuchungId(1L);plan.setJahr(0);plan.setVerbrauchSchaetzung(expected);
     plan.setMiete(LocalDate.of(2027,1,3));plan.setHinweis("Geprüfte Verbrauchsschätzung");
     ReflectionTestUtils.setField(plan,"createdAt",Instant.parse("2026-12-10T12:00:00Z"));session.persist(plan);
     var extra=new UmsatzZusatz();extra.setBezeichnung("Sonstige Einnahme");extra.setDatum(LocalDate.of(2026,12,10));
     extra.setBetrag(expected);extra.setVereinnahmt(true);extra.setQuelle("SONSTIGE");
     ReflectionTestUtils.setField(extra,"createdAt",Instant.parse("2026-12-10T12:00:00Z"));session.persist(extra);
     var state=new UmsatzWarnstand();state.setJahr(2026);state.setStufe(1);session.persist(state);
     tx.commit();planId=plan.getId();
    }
    try(var session=factory.openSession()) {
     var tx=session.beginTransaction();var plan=session.find(UmsatzPlanung.class,planId);
     assertEquals(0,expected.compareTo(plan.getVerbrauchSchaetzung()));assertEquals(LocalDate.of(2027,1,3),plan.getMiete());
     assertEquals(1,session.createQuery("from UmsatzZusatz",UmsatzZusatz.class).getResultList().size());
     assertEquals(1,session.find(UmsatzWarnstand.class,2026).getStufe());
     plan.setVerbrauchSchaetzung(expected.add(BigDecimal.ONE));tx.commit();
    }
    try(var session=factory.openSession()) {
     assertEquals(0,expected.add(BigDecimal.ONE).compareTo(session.find(UmsatzPlanung.class,planId).getVerbrauchSchaetzung()));
    }
   }
  }
 }
}
