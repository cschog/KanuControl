package com.kcserver.unit;
import com.kcserver.core.tenancy.TenantContext;
import com.kcserver.core.entity.Person;
import com.kcserver.vermietung.ical.*;
import com.kcserver.vermietung.ical.AirbnbImportRegistry.*;
import com.kcserver.vermietung.service.*;
import com.kcserver.vermietung.entity.*;
import com.kcserver.vermietung.repository.*;
import org.junit.jupiter.api.*;
import java.time.*;
import java.util.*;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class AirbnbAufgabenServiceTest {
    AirbnbImportRegistry registry;BuchungRepository bookings;AirbnbAufgabenService service;Config c;Entry e;Buchung b;
    @BeforeEach void setup(){
        TenantContext.setCurrentTenant("club_a");registry=mock(AirbnbImportRegistry.class);bookings=mock(BuchungRepository.class);service=new AirbnbAufgabenService(registry,bookings);
        c=new Config("club_a",7,true,"secret","10,11",1,null,null);e=new Entry("uid","TEST",LocalDate.of(2027,3,5),LocalDate.of(2027,3,7),9L,AirbnbImportWorker.OK,Instant.now());
        when(registry.forTenant("club_a")).thenReturn(List.of(c));when(registry.get("club_a",7,true)).thenReturn(Optional.of(c));when(registry.entries("club_a",7)).thenReturn(List.of(e));
        b=new Buchung();b.setId(9L);Mietobjekt o=new Mietobjekt();o.setId(7L);b.setMietobjekt(o);
        Person p=new Person();p.setVorname("Airbnb");p.setName("Gast TEST");b.setMieter(p);
        when(bookings.findById(9L)).thenReturn(Optional.of(b));when(bookings.findLockedById(9L)).thenReturn(Optional.of(b));
    }
    @AfterEach void clear(){TenantContext.clear();}
    @Test void neueBuchungNenntGastPersonenzahlUndBetragspruefung(){var task=service.list().getFirst();assertEquals(9L,task.buchungId());assertEquals(3,task.gruende().size());}
    @Test void fehlendeAngabenKoennenNichtWegbestaetigtWerden(){var task=service.list().getFirst();assertThrows(IllegalArgumentException.class,()->service.review(7,task.uid(),task.pruefsumme()));verify(registry,never()).reviewed(anyString(),anyLong(),anyString());}
    @Test void vollstaendigeAngabenKoennenNachPruefungErledigtWerden(){b.getMieter().setVorname("Erika");b.getMieter().setName("Beispiel");b.setAnzahlErwachsene(2);var task=service.list().getFirst();service.review(7,task.uid(),task.pruefsumme());verify(registry).reviewed("club_a",7,"uid");}
    @Test void gepruefteBuchungWirdNichtErneutVorgelegt(){b.getMieter().setVorname("Erika");b.getMieter().setName("Beispiel");b.setAnzahlErwachsene(2);when(registry.entries("club_a",7)).thenReturn(List.of(new Entry(e.uid(),e.referenz(),e.anreise(),e.abreise(),9L,e.hinweis(),e.gesehen(),true)));assertTrue(service.list().isEmpty());}
    @Test void veraltetePruefsummeWirdAbgelehnt(){var task=service.list().getFirst();b.getMieter().setVorname("Erika");b.getMieter().setName("Beispiel");b.setAnzahlErwachsene(2);assertThrows(RuntimeException.class,()->service.review(7,task.uid(),task.pruefsumme()));verify(registry,never()).reviewed(anyString(),anyLong(),anyString());}
    @Test void konfliktOhneKcBuchungWirdSichtbar(){when(registry.entries("club_a",7)).thenReturn(List.of(new Entry("uid","TEST",e.anreise(),e.abreise(),null,"Belegung prüfen",e.gesehen())));var task=service.list().getFirst();assertNull(task.buchungId());assertTrue(task.gruende().getFirst().contains("Belegung prüfen"));}
    @Test void aufgabenWerdenNurFuerAktuellenMandantenAbgefragt(){TenantContext.setCurrentTenant("club_b");assertTrue(service.list().isEmpty());verify(registry).forTenant("club_b");verifyNoInteractions(bookings);}
}
