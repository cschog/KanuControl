package kc.isolated;

import com.kcserver.core.repository.TeilnehmerRepository;
import jakarta.persistence.*;
import org.hibernate.SessionFactory;
import org.hibernate.cfg.Configuration;
import org.junit.jupiter.api.*;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.Query;
import java.util.*;
import static org.junit.jupiter.api.Assertions.*;

/** Prüft die tatsächliche Repository-JPQL isoliert mit H2, ohne Mandanten-/Produktivdaten. */
class TeilnehmerAvailableSichtbarkeitTest {
    private SessionFactory factory;
    @Entity(name="Person") @Table(name="available_person")
    public static class TestPerson {
        @Id Long id; String name; String vorname="Test"; boolean aktiv; boolean kjfpSichtbar;
        @OneToMany(mappedBy="person",cascade=CascadeType.ALL) List<TestMitglied> mitgliedschaften=new ArrayList<>();
        public TestPerson() {}
        TestPerson(long id,String name,boolean aktiv,boolean sichtbar) {
            this.id=id;this.name=name;this.aktiv=aktiv;this.kjfpSichtbar=sichtbar;
        }
    }
    @Entity(name="Mitglied") @Table(name="available_mitglied")
    public static class TestMitglied {
        @Id Long id; @ManyToOne TestPerson person; @ManyToOne TestVerein verein;
        public TestMitglied() {}
    }
    @Entity(name="Verein") @Table(name="available_verein")
    public static class TestVerein { @Id Long id; String abk; public TestVerein() {} }
    @Entity(name="Veranstaltung") @Table(name="available_event")
    public static class TestEvent { @Id Long id; public TestEvent() {} }
    @Entity(name="Teilnehmer") @Table(name="available_teilnehmer")
    public static class TestTeilnehmer {
        @Id Long id; @ManyToOne TestPerson person; @ManyToOne TestEvent veranstaltung;
        public TestTeilnehmer() {}
    }
    @BeforeEach void setup() {
        factory=new Configuration().addAnnotatedClass(TestPerson.class).addAnnotatedClass(TestMitglied.class)
            .addAnnotatedClass(TestVerein.class).addAnnotatedClass(TestEvent.class).addAnnotatedClass(TestTeilnehmer.class)
            .setProperty("hibernate.connection.url","jdbc:h2:mem:"+UUID.randomUUID())
            .setProperty("hibernate.hbm2ddl.auto","create-drop").buildSessionFactory();
        try(var session=factory.openSession()) {
            var tx=session.beginTransaction();
            var frei=new TestPerson(1,"Mitglied",true,true);
            var mieter=new TestPerson(2,"Mieter",true,false);
            var beides=new TestPerson(3,"MitgliedUndMieter",true,true);
            var inaktiv=new TestPerson(4,"Inaktiv",false,true);
            var zugeordnet=new TestPerson(5,"Zugeordnet",true,true);
            for(var p:List.of(frei,mieter,beides,inaktiv,zugeordnet))session.persist(p);
            var verein=new TestVerein();verein.id=1L;verein.abk="EKC";session.persist(verein);
            for(var p:List.of(frei,mieter,beides)) {
                var m=new TestMitglied();m.id=p.id;m.person=p;m.verein=verein;session.persist(m);
            }
            var event=new TestEvent();event.id=7L;session.persist(event);
            var t=new TestTeilnehmer();t.id=1L;t.person=zugeordnet;t.veranstaltung=event;session.persist(t);
            tx.commit();
        }
    }
    @AfterEach void close() {if(factory!=null)factory.close();}
    private List<Long> suche(boolean paged,String search,String verein,Boolean aktiv) throws Exception {
        var method=paged
            ? TeilnehmerRepository.class.getMethod("findAvailable",Long.class,String.class,String.class,Boolean.class,Pageable.class)
            : TeilnehmerRepository.class.getMethod("findAvailable",Long.class,String.class);
        try(var session=factory.openSession()) {
            var query=session.createQuery(method.getAnnotation(Query.class).value(),TestPerson.class)
                .setParameter("veranstaltungId",7L).setParameter("search",search);
            if(paged)query.setParameter("verein",verein).setParameter("aktiv",aktiv);
            return query.getResultList().stream().map(p->p.id).sorted().toList();
        }
    }
    @Test void beideAbfragenSchliessenReineMieterUndBereitsZugeordneteAus() throws Exception {
        assertEquals(List.of(1L,3L,4L),suche(false,null,null,null));
        assertEquals(List.of(1L,3L),suche(true,null,null,true));
    }
    @Test void namenssucheKannSichtbarkeitsfilterNichtUmgehen() throws Exception {
        assertEquals(List.of(3L),suche(false,"MIETER",null,null));
        assertEquals(List.of(3L),suche(true,"MIETER",null,true));
        assertTrue(suche(true,"Zugeordnet",null,true).isEmpty());
    }
    @Test void vereinUndAktivitaetBleibenMitSichtbarkeitKombiniert() throws Exception {
        assertEquals(List.of(1L,3L),suche(true,"", "ekc",true));
        assertEquals(List.of(4L),suche(true,null,null,false));
        assertEquals(List.of(1L,3L,4L),suche(true,null,null,null));
        assertTrue(suche(true,null,"unbekannt",true).isEmpty());
    }
}
