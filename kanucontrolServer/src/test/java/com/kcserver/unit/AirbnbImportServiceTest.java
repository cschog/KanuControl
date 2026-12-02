package com.kcserver.unit;
import com.kcserver.core.tenancy.TenantContext;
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

class AirbnbImportServiceTest {
    AirbnbImportRegistry registry;AirbnbImportFeed feed;AirbnbImportWorker worker;MietobjektRepository objects;AirbnbImportService service;Config c;
    @BeforeEach void setup(){TenantContext.setCurrentTenant("club_a");registry=mock(AirbnbImportRegistry.class);feed=mock(AirbnbImportFeed.class);worker=mock(AirbnbImportWorker.class);objects=mock(MietobjektRepository.class);service=new AirbnbImportService(registry,feed,worker,objects);
        c=new Config("club_a",7,true,"https://www.airbnb.com/calendar/ical/123.ics?t=secret","10,11",1,null,null);
        when(registry.get("club_a",7,false)).thenReturn(Optional.of(c));when(objects.findById(7L)).thenReturn(Optional.of(new Mietobjekt()));}
    @AfterEach void clear(){TenantContext.clear();}
    AirbnbImportFeed.Event event(String uid){return new AirbnbImportFeed.Event(uid,LocalDate.of(2027,3,5),LocalDate.of(2027,3,7),"REF"+uid,false);}
    @Test void fehlerhafterAbrufLoeschtUndAendertKeineBuchung(){when(feed.fetch(c.url())).thenThrow(new IllegalArgumentException("secret must not leak"));var view=service.sync(7);verifyNoInteractions(worker);verify(registry).result(eq(c),any(),argThat(s->!s.contains("secret")));assertTrue(view.linkVorhanden());assertFalse(view.toString().contains("secret"));}
    @Test void einzelkonfliktVerhindertAndereEreignisseNicht(){var a=event("a");var b=event("b");when(feed.fetch(c.url())).thenReturn(List.of(a,b));doThrow(new IllegalArgumentException("Bestand belegt")).when(worker).apply(eq(c),eq(a),any());service.sync(7);verify(worker).notice(eq(c),eq(a),any(),eq("Bestand belegt"));verify(worker).apply(eq(c),eq(b),any());verify(worker).finish(eq(c),eq(List.of(a,b)),any());}
    @Test void eintraegeVor2027WerdenNichtImportiert(){var old=new AirbnbImportFeed.Event("old",LocalDate.of(2026,12,31),LocalDate.of(2027,1,2),"OLD",false);when(feed.fetch(c.url())).thenReturn(List.of(old));service.sync(7);verify(worker,never()).apply(any(),any(),any());verify(worker).finish(eq(c),eq(List.of(old)),any());}
    @Test void deaktivierterImportRuftAirbnbNichtAuf(){when(registry.get("club_a",7,false)).thenReturn(Optional.of(new Config("club_a",7,false,c.url(),"10,11",2,null,null)));assertThrows(IllegalArgumentException.class,()->service.sync(7));verifyNoInteractions(feed,worker);}
    @Test void fremdeMandantenWerdenNichtAusKonfigurationUebernommen(){TenantContext.setCurrentTenant("club_b");assertThrows(IllegalArgumentException.class,()->service.sync(7));verifyNoInteractions(feed,worker);}
    @Test void schedulerStelltMandantenkontextAuchNachFehlerWiederHer(){
        Config b=new Config("club_b",8,true,c.url(),"10,11",1,null,null);when(registry.active()).thenReturn(List.of(c,b));
        var mockService=mock(AirbnbImportService.class);doThrow(new IllegalArgumentException()).when(mockService).sync(7);
        doAnswer(inv->{assertEquals("club_b",TenantContext.getCurrentTenant());return null;}).when(mockService).sync(8);
        new AirbnbImportScheduler(registry,mockService).sync();verify(mockService).sync(8);assertEquals("club_a",TenantContext.getCurrentTenant());
    }
}
