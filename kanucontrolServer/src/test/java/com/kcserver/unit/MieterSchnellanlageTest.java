package com.kcserver.unit;
import com.kcserver.core.entity.Person;
import com.kcserver.core.tenancy.TenantContext;
import com.kcserver.vermietung.dto.*;
import com.kcserver.vermietung.entity.Mieter;
import com.kcserver.vermietung.repository.MieterRepository;
import com.kcserver.vermietung.service.*;
import org.junit.jupiter.api.*;
import org.mockito.ArgumentCaptor;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.web.server.ResponseStatusException;
import java.util.*;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class MieterSchnellanlageTest {
    MieterRepository repo;MieterService mieter;JdbcTemplate jdbc;MieterSchnellanlageService service;
    @BeforeEach void setup(){TenantContext.setCurrentTenant("club_a");repo=mock(MieterRepository.class);mieter=mock(MieterService.class);jdbc=mock(JdbcTemplate.class);service=new MieterSchnellanlageService(repo,mieter,jdbc);}
    @AfterEach void clear(){TenantContext.clear();}
    Mieter existing(long id,String vorname,String name){var p=new Person();p.setId(id);p.setVorname(vorname);p.setName(name);p.setEmail("vorhanden@example.invalid");var m=new Mieter();m.setPerson(p);return m;}
    @Test void vorhandenerNameWirdOhneAenderungDerStammdatenUebernommen(){var m=existing(25,"Imme","Arink");when(repo.findAllByOrderByPersonNameAscPersonVornameAsc()).thenReturn(List.of(m));var result=service.zuordnen("  imme "," ARINK ",true);assertFalse(result.angelegt());assertEquals(25L,result.personId());assertEquals("vorhanden@example.invalid",m.getPerson().getEmail());verifyNoInteractions(mieter);}
    @Test void mehrteiligeNamenWerdenMitNormalisiertenLeerzeichenVerglichen(){when(repo.findAllByOrderByPersonNameAscPersonVornameAsc()).thenReturn(List.of(existing(25,"Anna Maria","van der Berg")));assertEquals(25L,service.zuordnen("Anna  Maria","van\u00a0der Berg",false).personId());verifyNoInteractions(mieter);}
    @Test void neuerMieterWirdNurMitNamenUndAirbnbKennzeichnungAngelegt(){var saved=new MieterDTO();saved.setPersonId(25L);saved.setVorname("Imme");saved.setName("Arink");when(mieter.create(any())).thenReturn(saved);var result=service.zuordnen(" Imme "," Arink ",true);assertTrue(result.angelegt());assertEquals(25L,result.personId());var capture=ArgumentCaptor.forClass(MieterSaveDTO.class);verify(mieter).create(capture.capture());var dto=capture.getValue();assertEquals("Imme",dto.getVorname());assertEquals("Arink",dto.getName());assertTrue(dto.isAirbnb());assertNull(dto.getEmail());assertNull(dto.getStrasse());}
    @Test void namensgleicheMieterWerdenNichtWillkuerlichAusgewaehlt(){when(repo.findAllByOrderByPersonNameAscPersonVornameAsc()).thenReturn(List.of(existing(25,"Alex","Beispiel"),existing(26,"Alex","Beispiel")));assertEquals(409,assertThrows(ResponseStatusException.class,()->service.zuordnen("Alex","Beispiel",false)).getStatusCode().value());verifyNoInteractions(mieter);}
    @Test void zusammengefuehrteAlteintraegeZaehlenNichtAlsZweiterTreffer(){var old=existing(25,"Imme","Arink");old.setZusammengefuehrtIn(2L);when(repo.findAllByOrderByPersonNameAscPersonVornameAsc()).thenReturn(List.of(old,existing(26,"Imme","Arink")));assertEquals(26L,service.zuordnen("Imme","Arink",true).personId());verifyNoInteractions(mieter);}
    @Test void fehlenderMandantVerhindertAlleZugriffe(){TenantContext.clear();assertThrows(IllegalStateException.class,()->service.zuordnen("Imme","Arink",true));verifyNoInteractions(repo,mieter,jdbc);}
    @Test void unvollstaendigeNamenWerdenNichtAngelegt(){for(String name:List.of(""," ","x".repeat(101)))assertThrows(IllegalArgumentException.class,()->service.zuordnen("Imme",name,true));verifyNoInteractions(repo,mieter,jdbc);}
    @Test void erneuterAufrufFindetBereitsAngelegtenMieter(){var saved=new MieterDTO();saved.setPersonId(25L);saved.setVorname("Imme");saved.setName("Arink");when(mieter.create(any())).thenReturn(saved);when(repo.findAllByOrderByPersonNameAscPersonVornameAsc()).thenReturn(List.of(),List.of(existing(25,"Imme","Arink")));assertTrue(service.zuordnen("Imme","Arink",true).angelegt());assertFalse(service.zuordnen("Imme","Arink",true).angelegt());verify(mieter,times(1)).create(any());}
}
