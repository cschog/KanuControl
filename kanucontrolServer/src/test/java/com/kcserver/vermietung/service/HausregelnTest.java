package com.kcserver.vermietung.service;
import com.kcserver.vermietung.entity.*;
import com.kcserver.vermietung.dto.MietobjektDTO;
import com.kcserver.vermietung.repository.MietobjektRepository;
import org.junit.jupiter.api.Test;
import java.util.*;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;
import static com.kcserver.vermietung.service.VorlagenModell.*;
class HausregelnTest {
 @Test void bestandUndNeueObjekteBleibenStandardmaessigVerpflichtet() {
  assertTrue(new Mietobjekt().isHausregelnErforderlich());
  assertTrue(new Buchung().isHausregelnErforderlich());
 }
 @Test void einstellungWirdExplizitGespeichertUndVonAltenClientsErhalten() {
  var repo=mock(MietobjektRepository.class);var o=new Mietobjekt();o.setId(1L);
  when(repo.findById(1L)).thenReturn(Optional.of(o));when(repo.save(any())).thenAnswer(x->x.getArgument(0));
  var service=new MietobjektService(repo);var d=new MietobjektDTO();d.setBezeichnung("Container");
  d.setHausregelnErforderlich(false);assertFalse(service.update(1L,d).getHausregelnErforderlich());
  d.setHausregelnErforderlich(null);assertFalse(service.update(1L,d).getHausregelnErforderlich());
  d.setHausregelnErforderlich(true);assertTrue(service.update(1L,d).getHausregelnErforderlich());
 }
 @Test void dokumenteUndMailUnterdrueckenVerpflichtungNurBeiDeaktivierung() {
  var v=new Vorlage(1L,"Buchung","Bitte beachtet die Hausregeln: {{hausregeln_url}}",List.of(
   new Block("Regeln","Bitte beachtet unsere Hausregeln: {{hausregeln_url}}",Bedingung.IMMER,List.of()),
   new Block("Ankunft","Bitte vereinbart die Ankunft.",Bedingung.IMMER,List.of())));
  var aus=Map.of("_hausregeln_erforderlich","false","hausregeln_url","");
  assertEquals(List.of("Bitte vereinbart die Ankunft."),texte(v,aus,Set.of(Bedingung.IMMER)));
  assertTrue(ersetzen(v.mailtext(),aus).isBlank());
  var an=Map.of("_hausregeln_erforderlich","true","hausregeln_url","https://verein.de/regeln");
  assertTrue(texte(v,an,Set.of(Bedingung.IMMER)).getFirst().contains("https://verein.de/regeln"));
 }
}
