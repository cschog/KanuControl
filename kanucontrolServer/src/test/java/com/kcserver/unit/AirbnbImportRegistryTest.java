package com.kcserver.unit;
import com.kcserver.vermietung.ical.*;
import com.kcserver.vermietung.ical.AirbnbImportRegistry.*;
import liquibase.*;
import liquibase.database.DatabaseFactory;
import liquibase.database.jvm.JdbcConnection;
import liquibase.resource.ClassLoaderResourceAccessor;
import org.junit.jupiter.api.*;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.DriverManagerDataSource;
import java.time.*;
import java.util.*;
import static org.junit.jupiter.api.Assertions.*;

class AirbnbImportRegistryTest {
    AirbnbImportRegistry registry; Liquibase lb; DriverManagerDataSource ds;
    @BeforeEach void setup() throws Exception {
        ds=new DriverManagerDataSource("jdbc:h2:mem:"+UUID.randomUUID()+";MODE=PostgreSQL;DB_CLOSE_DELAY=-1","sa","");
        var db=DatabaseFactory.getInstance().findCorrectDatabaseImplementation(new JdbcConnection(ds.getConnection()));db.setDefaultSchemaName("PUBLIC");
        lb=new Liquibase("db/changelog/changes-global/2026-12-02-airbnb-kalender-import.xml",new ClassLoaderResourceAccessor(),db);lb.update(new Contexts(),new LabelExpression());
        registry=new AirbnbImportRegistry(new JdbcTemplate(ds));
    }
    @AfterEach void close() throws Exception {lb.close();}
    Config create(String tenant) {
        registry.save(tenant,7,true,"https://www.airbnb.com/calendar/ical/123.ics?t=example","20",0);
        return registry.get(tenant,7,false).orElseThrow();
    }
    Entry entry(String uid,Long id,String notice){return new Entry(uid,"TEST",LocalDate.of(2027,3,5),LocalDate.of(2027,3,7),id,notice,Instant.parse("2026-12-02T12:00:00Z"));}
    @Test void gleicheIdsBleibenMandantenspezifisch(){
        Config a=create("club_a"),b=create("club_b");registry.entry(a,entry("uid",9L,"A"));registry.entry(b,entry("uid",9L,"B"));
        assertEquals("A",registry.entries("club_a",7).getFirst().hinweis());assertEquals("B",registry.entries("club_b",7).getFirst().hinweis());
        assertEquals(1,registry.forTenant("club_a").size());assertEquals(2,registry.active().size());
    }
    @Test void geprueftBleibtBeiGleichenAbrufenErhalten(){
        Config c=create("club_a");registry.entry(c,entry("uid",9L,"OK"));registry.reviewed("club_a",7,"uid");
        registry.entry(c,entry("uid",9L,"OK"));assertTrue(registry.entries("club_a",7).getFirst().geprueft());
        registry.entry(c,entry("uid",9L,"FEHLT"));assertFalse(registry.entries("club_a",7).getFirst().geprueft());
    }
    @Test void neueZeitenOeffnenAufgabeErneut(){
        Config c=create("club_a");registry.entry(c,entry("uid",9L,"OK"));registry.reviewed("club_a",7,"uid");
        registry.entry(c,new Entry("uid","TEST",LocalDate.of(2027,3,6),LocalDate.of(2027,3,8),9L,"OK",Instant.now()));
        assertFalse(registry.entries("club_a",7).getFirst().geprueft());
    }
    @Test void alteVersionKannKonfigurationNichtUeberschreiben(){
        create("club_a");registry.save("club_a",7,false,"https://www.airbnb.com/calendar/ical/123.ics?t=example","20",1);
        assertThrows(org.springframework.web.server.ResponseStatusException.class,()->registry.save("club_a",7,true,"x","20",1));
    }
    @Test void eineBuchungKannNichtZweiEreignisseBekommen(){
        Config c=create("club_a");registry.entry(c,entry("uid1",9L,"OK"));
        assertThrows(org.springframework.dao.DataIntegrityViolationException.class,()->registry.entry(c,entry("uid2",9L,"OK")));
    }
    @Test void fehlerErsetzenKeineBuchungenUndSindVersionsgebunden(){
        Config c=create("club_a");registry.entry(c,entry("uid",9L,"OK"));registry.result(c,Instant.now(),"Netzwerkfehler");
        assertEquals("Netzwerkfehler",registry.get("club_a",7,false).orElseThrow().fehler());assertEquals(1,registry.entries("club_a",7).size());
        registry.save("club_a",7,false,c.url(),c.bereiche(),1);registry.result(c,Instant.now(),"alter Abruf");
        assertNotEquals("alter Abruf",registry.get("club_a",7,false).orElseThrow().fehler());
    }
    @Test void migrationKannZurueckgenommenWerden() throws Exception {
        create("club_a");lb.rollback(1,new Contexts(),new LabelExpression());
        assertThrows(org.springframework.jdbc.BadSqlGrammarException.class,()->registry.get("club_a",7,false));
    }
    @Test void bestandskonfliktRolltAuchNeuErzeugtenGastZurueck() {
        var jdbc=new JdbcTemplate(ds);jdbc.execute("CREATE TABLE test_gast (id BIGINT PRIMARY KEY)");
        Config c=create("club_a");
        var objects=org.mockito.Mockito.mock(com.kcserver.vermietung.repository.MietobjektRepository.class);
        var bookings=org.mockito.Mockito.mock(com.kcserver.vermietung.repository.BuchungRepository.class);
        var service=org.mockito.Mockito.mock(com.kcserver.vermietung.service.BuchungService.class);
        var guests=org.mockito.Mockito.mock(com.kcserver.vermietung.service.MieterService.class);
        var o=new com.kcserver.vermietung.entity.Mietobjekt();o.setId(7L);o.setBezeichnung("Bootshaus");o.setAirbnbAktiv(true);o.setAnreisezeit(LocalTime.of(16,0));o.setAbreisezeit(LocalTime.of(14,0));
        for(long id:List.of(10L,11L)){var b=new com.kcserver.vermietung.entity.Mietbereich();b.setId(id);b.setBezeichnung(id==10?"Erdgeschoss mit Wiese":"Obergeschoss");b.setAirbnbAktiv(true);b.setMietobjekt(o);o.getMietbereiche().add(b);}
        var komplett=new com.kcserver.vermietung.entity.Mietbereich();komplett.setId(20L);komplett.setBezeichnung("Bootshaus komplett");komplett.setAirbnbAktiv(true);komplett.setAirbnbInserat(true);komplett.setMietobjekt(o);komplett.getBelegteMietbereiche().addAll(o.getMietbereiche());o.getMietbereiche().add(komplett);
        org.mockito.Mockito.when(objects.findById(7L)).thenReturn(Optional.of(o));
        org.mockito.Mockito.when(guests.create(org.mockito.ArgumentMatchers.any())).thenAnswer(inv->{jdbc.update("INSERT INTO test_gast VALUES (25)");var dto=new com.kcserver.vermietung.dto.MieterDTO();dto.setPersonId(25L);return dto;});
        org.mockito.Mockito.when(service.create(org.mockito.ArgumentMatchers.any())).thenThrow(new IllegalArgumentException("Bestand belegt"));
        var target=new com.kcserver.vermietung.service.AirbnbImportWorker(registry,objects,bookings,service,guests);
        var proxyFactory=new org.springframework.aop.framework.ProxyFactory(target);
        proxyFactory.addAdvice(new org.springframework.transaction.interceptor.TransactionInterceptor(new org.springframework.jdbc.datasource.DataSourceTransactionManager(ds),new org.springframework.transaction.annotation.AnnotationTransactionAttributeSource()));
        var worker=(com.kcserver.vermietung.service.AirbnbImportWorker)proxyFactory.getProxy();
        com.kcserver.core.tenancy.TenantContext.setCurrentTenant("club_a");
        try {
            var event=new AirbnbImportFeed.Event("uid",LocalDate.of(2027,3,5),LocalDate.of(2027,3,7),"TEST",false);
            assertThrows(IllegalArgumentException.class,()->worker.apply(c,event,Instant.now()));
            assertEquals(0,jdbc.queryForObject("SELECT count(*) FROM test_gast",Integer.class));assertTrue(registry.entries("club_a",7).isEmpty());
            worker.notice(c,event,Instant.now(),"Bestand belegt");assertNull(registry.entries("club_a",7).getFirst().buchungId());
        } finally {com.kcserver.core.tenancy.TenantContext.clear();}
    }
}
