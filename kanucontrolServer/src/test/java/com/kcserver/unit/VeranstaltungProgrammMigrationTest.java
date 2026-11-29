package com.kcserver.unit;

import liquibase.Liquibase;
import liquibase.database.DatabaseFactory;
import liquibase.database.jvm.JdbcConnection;
import liquibase.resource.ClassLoaderResourceAccessor;
import org.junit.jupiter.api.Test;
import java.sql.DriverManager;
import java.util.UUID;
import static org.assertj.core.api.Assertions.*;

class VeranstaltungProgrammMigrationTest {
    @Test void mandantenGetrenntMigrationWiederholbarUndEventLoeschenRaeumtDateiAuf() throws Exception {
        try (var c = DriverManager.getConnection("jdbc:h2:mem:" + UUID.randomUUID() + ";MODE=PostgreSQL")) {
            var sql = c.createStatement();
            for (String schema : new String[]{"TENANT_A", "TENANT_B"}) {
                sql.execute("CREATE SCHEMA " + schema); c.setSchema(schema);
                sql.execute("CREATE TABLE veranstaltung(id BIGINT PRIMARY KEY)"); sql.execute("INSERT INTO veranstaltung VALUES(42)");
                var db = DatabaseFactory.getInstance().findCorrectDatabaseImplementation(new JdbcConnection(c));
                db.setDefaultSchemaName(schema); db.setLiquibaseSchemaName(schema);
                var migration = new Liquibase("db/changelog/changes/20261129-01-veranstaltung-programm.xml", new ClassLoaderResourceAccessor(), db);
                migration.update(""); migration.update("");
            }
            sql.execute("INSERT INTO TENANT_A.veranstaltung_programm(veranstaltung_id,dateiname,dateigroesse,seiten,version,inhalt,created_at) VALUES(42,'Programm.pdf',1,1,'v1',X'00',CURRENT_TIMESTAMP)");
            var rows = sql.executeQuery("SELECT COUNT(*) FROM TENANT_B.veranstaltung_programm"); rows.next(); assertThat(rows.getInt(1)).isZero();
            sql.execute("DELETE FROM TENANT_A.veranstaltung WHERE id=42");
            rows = sql.executeQuery("SELECT COUNT(*) FROM TENANT_A.veranstaltung_programm"); rows.next(); assertThat(rows.getInt(1)).isZero();
        }
    }
    @Test void mappingFunktioniertMitDerUnveraendertenHibernateNamensstrategieAusDev() throws Exception {
        String url = "jdbc:h2:mem:programm_mapping_" + UUID.randomUUID() + ";MODE=PostgreSQL;DB_CLOSE_DELAY=-1";
        try (var c = DriverManager.getConnection(url)) {
            c.createStatement().execute("CREATE TABLE veranstaltung(id BIGINT PRIMARY KEY)");
            c.createStatement().execute("INSERT INTO veranstaltung VALUES(42)");
            var db = DatabaseFactory.getInstance().findCorrectDatabaseImplementation(new JdbcConnection(c));
            new Liquibase("db/changelog/changes/20261129-01-veranstaltung-programm.xml", new ClassLoaderResourceAccessor(), db).update("");
            c.createStatement().execute("INSERT INTO veranstaltung_programm(veranstaltung_id,dateiname,dateigroesse,seiten,version,inhalt,created_at) VALUES(42,'Programm.pdf',1,1,'v1',X'00',CURRENT_TIMESTAMP)");
            c.commit(); // Liquibase leaves auto-commit disabled; the ORM uses a separate connection.
        }
        // JpaMultiTenantConfig uses Hibernate's default naming, unlike Spring Boot's JUnit config.
        var registry = new org.hibernate.boot.registry.StandardServiceRegistryBuilder()
                .applySetting("hibernate.connection.url", url)
                .applySetting("hibernate.connection.driver_class", "org.h2.Driver")
                .applySetting("hibernate.hbm2ddl.auto", "validate")
                .build();
        try (var factory = new org.hibernate.boot.MetadataSources(registry)
                .addAnnotatedClass(com.kcserver.kjfp.entity.VeranstaltungProgramm.class)
                .buildMetadata().buildSessionFactory();
             var session = factory.openSession()) {
            var programm = session.find(com.kcserver.kjfp.entity.VeranstaltungProgramm.class, 42L);
            assertThat(programm.getDateiname()).isEqualTo("Programm.pdf");
            assertThat(programm.getVeranstaltungId()).isEqualTo(42L);
            assertThat(programm.getInhalt()).containsExactly((byte)0);
        } finally {
            org.hibernate.boot.registry.StandardServiceRegistryBuilder.destroy(registry);
        }
    }

}
