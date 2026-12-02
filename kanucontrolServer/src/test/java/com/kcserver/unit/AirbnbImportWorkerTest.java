package com.kcserver.unit;
import com.kcserver.core.tenancy.TenantContext;
import com.kcserver.core.entity.Person;
import com.kcserver.vermietung.ical.*;
import com.kcserver.vermietung.ical.AirbnbImportRegistry.*;
import com.kcserver.vermietung.service.*;
import com.kcserver.vermietung.entity.*;
import com.kcserver.vermietung.dto.*;
import com.kcserver.vermietung.enumtype.*;
import com.kcserver.vermietung.repository.*;
import org.junit.jupiter.api.*;
import java.time.*;
import java.util.*;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;
import org.mockito.ArgumentCaptor;

class AirbnbImportWorkerTest {
    AirbnbImportRegistry registry; MietobjektRepository objekte; BuchungRepository buchungen; BuchungService service; MieterService mieter;
    AirbnbImportWorker worker; Mietobjekt o; Config c; AirbnbImportFeed.Event event; Instant time=Instant.parse("2026-12-02T12:00:00Z");
    @BeforeEach void setup(){
        TenantContext.setCurrentTenant("club_a");registry=mock(AirbnbImportRegistry.class);objekte=mock(MietobjektRepository.class);
        buchungen=mock(BuchungRepository.class);service=mock(BuchungService.class);mieter=mock(MieterService.class);
        worker=new AirbnbImportWorker(registry,objekte,buchungen,service,mieter);
        c=new Config("club_a",7,true,"https://www.airbnb.com/calendar/ical/123.ics?t=example","20",1,null,null);
        when(registry.get("club_a",7,true)).thenReturn(Optional.of(c));
        o=new Mietobjekt();o.setId(7L);o.setBezeichnung("Bootshaus");o.setAirbnbAktiv(true);o.setAnreisezeit(LocalTime.of(16,0));o.setAbreisezeit(LocalTime.of(14,0));
        for(long id:List.of(10L,11L)){var b=new Mietbereich();b.setId(id);b.setBezeichnung(id==10?"Erdgeschoss mit Wiese":"Obergeschoss");b.setAirbnbAktiv(true);b.setMietobjekt(o);o.getMietbereiche().add(b);}
        var komplett=new Mietbereich();komplett.setId(20L);komplett.setBezeichnung("Bootshaus komplett");komplett.setAirbnbAktiv(true);komplett.setAirbnbInserat(true);komplett.setMietobjekt(o);komplett.getBelegteMietbereiche().addAll(o.getMietbereiche());o.getMietbereiche().add(komplett);
        when(objekte.findById(7L)).thenReturn(Optional.of(o));
        event=new AirbnbImportFeed.Event("uid@airbnb.com",LocalDate.of(2027,3,5),LocalDate.of(2027,3,7),"TEST123",false);
    }
    @AfterEach void clear(){TenantContext.clear();}
    Entry old(){return new Entry(event.uid(),event.referenz(),event.anreise(),event.abreise(),9L,AirbnbImportWorker.OK,time);}
    Buchung booking(){var b=new Buchung();b.setId(9L);b.setMietobjekt(o);b.setBuchungsquelle(Buchungsquelle.AIRBNB);b.setStatus(Buchungsstatus.BESTAETIGT);
        b.setAnreise(event.anreise().atTime(o.getAnreisezeit()));b.setAbreise(event.abreise().atTime(o.getAbreisezeit()));return b;}
    void existing(Buchung b){when(registry.entries("club_a",7)).thenReturn(List.of(old()));when(buchungen.findLockedById(9L)).thenReturn(Optional.of(b));}
    @Test void neueBuchungHatNurBootshausKomplettAirbnbUndBestaetigtOhneMail(){
        MieterDTO guest=new MieterDTO();guest.setPersonId(25L);when(mieter.create(any())).thenReturn(guest);
        BuchungDTO created=new BuchungDTO();created.setId(9L);when(service.create(any())).thenReturn(created);
        Buchung b=booking();b.setStatus(Buchungsstatus.RESERVIERT);when(buchungen.findById(9L)).thenReturn(Optional.of(b));
        worker.apply(c,event,time);
        var dto=ArgumentCaptor.forClass(BuchungDTO.class);verify(service).create(dto.capture());
        assertEquals(List.of(20L),dto.getValue().getMietbereichIds());assertEquals(Buchungsquelle.AIRBNB,dto.getValue().getBuchungsquelle());
        assertEquals(event.anreise().atTime(16,0),dto.getValue().getAnreise());assertEquals(event.abreise().atTime(14,0),dto.getValue().getAbreise());
        assertEquals(25L,dto.getValue().getMieterId());assertEquals("TEST123",dto.getValue().getFruehereBuchungsnummer());
        assertEquals(Buchungsstatus.BESTAETIGT,b.getStatus());verify(service,never()).aendereStatus(any(),any(),any(),anyBoolean(),any());
        verify(registry).entry(eq(c),argThat(e->Objects.equals(e.buchungId(),9L)));
    }
    @Test void gleicheUidErzeugtKeineDoppelanlageUndBehaeltLokaleDaten(){
        Buchung b=booking();b.setBemerkung("Lokal ergänzt");Person p=new Person();p.setVorname("Gast");p.setName("Beispiel");b.setMieter(p);existing(b);
        worker.apply(c,event,time);verifyNoInteractions(service,mieter);assertEquals("Lokal ergänzt",b.getBemerkung());assertSame(p,b.getMieter());
    }
    @Test void vor2027WirdNichtAngelegt(){
        worker.apply(c,new AirbnbImportFeed.Event("old",LocalDate.of(2026,12,31),LocalDate.of(2027,1,3),"OLD",false),time);
        verifyNoInteractions(service,mieter);verify(registry,never()).entry(any(),any());
    }
    @Test void einzelneEtagenMuessenNichtFuerAirbnbBuchbarSein(){
        o.getMietbereiche().stream().filter(b->b.getId()!=20).forEach(b->b.setAirbnbAktiv(false));
        assertEquals(Set.of(20L),AirbnbImportWorker.bereiche(o));
    }
    @Test void mehrAlsEinInseratWirdAbgelehnt(){o.getMietbereiche().stream().filter(b->b.getId()==10).findFirst().orElseThrow().setAirbnbInserat(true);assertThrows(IllegalArgumentException.class,()->AirbnbImportWorker.bereiche(o));}
    @Test void fehlendeBelegungWirdAbgelehnt(){o.getMietbereiche().stream().filter(b->b.getId()==20).findFirst().orElseThrow().getBelegteMietbereiche().clear();assertThrows(IllegalArgumentException.class,()->AirbnbImportWorker.bereiche(o));}
    @Test void fremdeObjekteWerdenAbgelehnt(){o.setBezeichnung("Bootsplatz");assertThrows(IllegalArgumentException.class,()->worker.apply(c,event,time));verifyNoInteractions(service,mieter);}
    @Test void fehlendesOgUndGeaenderteBereicheWerdenAbgelehnt(){o.getMietbereiche().stream().filter(b->b.getId()==20).findFirst().orElseThrow().getBelegteMietbereiche().removeIf(b->b.getId()==11);assertThrows(IllegalArgumentException.class,()->worker.apply(c,event,time));verifyNoInteractions(service,mieter);}
    @Test void mandantenwechselWirdAbgelehnt(){TenantContext.setCurrentTenant("club_b");assertThrows(IllegalStateException.class,()->worker.apply(c,event,time));verifyNoInteractions(service,mieter);}
    @Test void deaktivierungOderAlteVersionVerhindertImport(){when(registry.get("club_a",7,true)).thenReturn(Optional.of(new Config("club_a",7,false,c.url(),"20",2,null,null)));assertThrows(RuntimeException.class,()->worker.apply(c,event,time));verifyNoInteractions(service,mieter);}
    @Test void manuellVorhandeneAirbnbBuchungWirdNichtDupliziert(){when(buchungen.findAll()).thenReturn(List.of(booking()));assertThrows(IllegalArgumentException.class,()->worker.apply(c,event,time));verifyNoInteractions(service,mieter);}
    @Test void zeitAenderungErhaeltErgaenzteDaten(){
        Buchung b=booking();existing(b);BuchungDTO dto=new BuchungDTO();dto.setBemerkung("Lokale Notiz");dto.setMieterId(99L);when(service.getById(9L)).thenReturn(dto);
        worker.apply(c,new AirbnbImportFeed.Event(event.uid(),event.anreise().plusDays(1),event.abreise().plusDays(1),event.referenz(),false),time);
        verify(service).update(9L,dto);assertEquals("Lokale Notiz",dto.getBemerkung());assertEquals(99L,dto.getMieterId());assertEquals(event.anreise().plusDays(1).atTime(16,0),dto.getAnreise());
    }
    @Test void lokaleTerminverschiebungWirdNichtUeberschrieben(){
        Buchung b=booking();b.setAnreise(b.getAnreise().plusDays(2));existing(b);
        assertThrows(IllegalArgumentException.class,()->worker.apply(c,new AirbnbImportFeed.Event(event.uid(),event.anreise().plusDays(1),event.abreise().plusDays(1),event.referenz(),false),time));verifyNoInteractions(service,mieter);
    }
    @Test void stornierungWirdNurGemeldet(){
        Buchung b=booking();existing(b);worker.apply(c,new AirbnbImportFeed.Event(event.uid(),event.anreise(),event.abreise(),event.referenz(),true),time);
        assertEquals(Buchungsstatus.BESTAETIGT,b.getStatus());verifyNoInteractions(service,mieter);verify(registry).entry(eq(c),argThat(e->e.hinweis().contains("Stornierung")));
    }
    @Test void verschwundeneBuchungWirdNichtGeloescht(){
        existing(booking());worker.finish(c,List.of(),time);verifyNoInteractions(service,mieter);verify(registry).entry(eq(c),argThat(e->e.hinweis().contains("Nicht mehr")));verify(registry).result(c,time,null);
    }
    @Test void passendeBestehendeBuchungKannVerknuepftWerden(){
        when(registry.entries("club_a",7)).thenReturn(List.of(new Entry(event.uid(),event.referenz(),event.anreise(),event.abreise(),null,"Konflikt",time)));
        when(buchungen.findLockedById(9L)).thenReturn(Optional.of(booking()));worker.link(c,event.uid(),9L);
        verify(registry).entry(eq(c),argThat(e->Objects.equals(e.buchungId(),9L)));verifyNoInteractions(service,mieter);
    }
}
