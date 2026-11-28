package com.kcserver.kjfp.service.beitrag;

import com.kcserver.kjfp.entity.beitraege.*;
import jakarta.persistence.*;
import org.junit.jupiter.api.Test;
import org.springframework.orm.jpa.LocalContainerEntityManagerFactoryBean;
import org.springframework.orm.jpa.vendor.HibernateJpaVendorAdapter;
import org.springframework.jdbc.datasource.DriverManagerDataSource;
import java.util.*;
import static org.junit.jupiter.api.Assertions.*;

/** Exercises the real JPA cascade and database FK, independently of service mocks. */
class BeitragsstrukturPersistenceTest {
    @Test void unusedRulesCascadeAndReferencedDeletionFailsWithoutTouchingOtherTenant() throws Exception {
        var ds = new DriverManagerDataSource("jdbc:h2:mem:mkv_" + UUID.randomUUID() + ";DB_CLOSE_DELAY=-1", "sa", "");
        var factory = new LocalContainerEntityManagerFactoryBean(); factory.setDataSource(ds);
        factory.setPackagesToScan("com.kcserver.core.entity", "com.kcserver.kjfp.entity", "com.kcserver.vermietung.entity");
        factory.setJpaVendorAdapter(new HibernateJpaVendorAdapter());
        factory.setJpaPropertyMap(Map.of("hibernate.hbm2ddl.auto", "create-drop", "hibernate.physical_naming_strategy", "org.hibernate.boot.model.naming.CamelCaseToUnderscoresNamingStrategy"));
        factory.afterPropertiesSet();
        try (var emf = factory.getObject(); var em = emf.createEntityManager()) {
            em.getTransaction().begin();
            var s = new Beitragsstruktur(); s.setName("Unbenutzt"); s.setAktiv(true);
            var rule = new Beitragsregel(); rule.setStruktur(s); rule.setSortierung(0); rule.setBeitrag(java.math.BigDecimal.TEN);
            s.setRegeln(new ArrayList<>(List.of(rule)));
            org.springframework.test.util.ReflectionTestUtils.setField(s, "createdAt", java.time.Instant.now());
            org.springframework.test.util.ReflectionTestUtils.setField(rule, "createdAt", java.time.Instant.now());
            em.persist(s); em.flush();
            Long id = s.getId(); em.clear(); em.remove(em.find(Beitragsstruktur.class, id)); em.flush();
            assertEquals(0L, em.createQuery("select count(r) from Beitragsregel r", Long.class).getSingleResult());
            em.getTransaction().commit();
            // Reproduce FK failure without needing a complete business event fixture.
            try (var c = ds.getConnection(); var sql = c.createStatement()) {
                sql.execute("CREATE SCHEMA OTHER_TENANT");
                sql.execute("CREATE TABLE OTHER_TENANT.historie(id BIGINT, betrag DECIMAL)");
                sql.execute("INSERT INTO OTHER_TENANT.historie VALUES(1,100)");

                sql.execute("INSERT INTO beitragsstruktur(id,name,aktiv,is_template,system,created_at) VALUES(999,'Referenziert',TRUE,FALSE,FALSE,CURRENT_TIMESTAMP)");
                sql.execute("INSERT INTO verein(id,name,abk,country_code,hausverein,kjfp_verein,created_at) VALUES(999,'Verein','V','DE',FALSE,TRUE,CURRENT_TIMESTAMP)");
                sql.execute("INSERT INTO veranstaltung(id,name,beginn_datum,ende_datum,verein_id,beitragsstruktur_id,aktiv,kjfp_aktiv,fahrten_aktiv,individuelle_gebuehren,created_at) VALUES(999,'Historie',CURRENT_DATE,CURRENT_DATE,999,999,TRUE,TRUE,FALSE,FALSE,CURRENT_TIMESTAMP)");
                assertThrows(java.sql.SQLException.class, () -> sql.execute("DELETE FROM beitragsstruktur WHERE id=999"));
                try (var rs = sql.executeQuery("SELECT name FROM beitragsstruktur WHERE id=999")) { assertTrue(rs.next()); assertEquals("Referenziert", rs.getString(1)); }
                try (var rs = sql.executeQuery("SELECT betrag FROM OTHER_TENANT.historie")) { assertTrue(rs.next()); assertEquals(100, rs.getInt(1)); }
            }
        } finally { factory.destroy(); }
    }
}
