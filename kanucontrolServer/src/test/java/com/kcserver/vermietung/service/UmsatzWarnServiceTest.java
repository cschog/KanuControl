package com.kcserver.vermietung.service;
import com.kcserver.vermietung.config.*;
import com.kcserver.vermietung.dto.*;
import com.kcserver.vermietung.entity.*;
import com.kcserver.vermietung.repository.*;
import org.junit.jupiter.api.*;
import org.mockito.ArgumentCaptor;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.*;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;
class UmsatzWarnServiceTest {
 UmsatzService revenue=mock(UmsatzService.class);UmsatzEinstellungRepository configs=mock(UmsatzEinstellungRepository.class);
 UmsatzWarnstandRepository states=mock(UmsatzWarnstandRepository.class);HausmeisterBerichtFreigabe env=mock(HausmeisterBerichtFreigabe.class);
 SmtpMailProperties smtp=new SmtpMailProperties();JavaMailSender sender=mock(JavaMailSender.class);
 ObjectProvider<JavaMailSender> provider=mock(ObjectProvider.class);
 UmsatzEinstellung config=new UmsatzEinstellung();List<UmsatzWarnstand> stored=new ArrayList<>();UmsatzWarnService service;
 @BeforeEach void setup(){config.setWarnmails(true);config.setEmpfaenger("admin@example.org");config.setCc("cc@example.org");smtp.setEnabled(true);smtp.setFrom("kc@example.org");when(env.isProduction()).thenReturn(true);when(provider.getIfAvailable()).thenReturn(sender);when(configs.lock()).thenReturn(config);when(revenue.jahre()).thenAnswer(i->new TreeSet<>(Set.of(2026)));when(states.findAll()).thenAnswer(i->stored);when(states.save(any())).thenAnswer(i->{var s=i.<UmsatzWarnstand>getArgument(0);if(stored.isEmpty())stored.add(s);return s;});when(states.findById(anyInt())).thenAnswer(i->stored.stream().filter(s->s.getJahr().equals(i.<Integer>getArgument(0))).findFirst());service=new UmsatzWarnService(revenue,states,new UmsatzWarnJahrService(revenue,configs,states,env,smtp,provider));}
 UmsatzDTO data(String amount){var n=new BigDecimal(amount);return new UmsatzDTO(2026,LocalDate.of(2026,6,1),UmsatzBerechnung.status(UmsatzBerechnung.stufe(n,config)),n.compareTo(config.getMaximum())>=0,BigDecimal.ZERO,n,n,config.getMaximum(),config.getGelb(),config.getRot(),config.getMaximum().subtract(n),BigDecimal.ZERO,List.of(),List.of(),List.of());}
 void change(String amount){when(revenue.get(2026,config)).thenReturn(data(amount));service.aktualisieren("Buchung #42");}
 @Test void nurHoehereStufeUndNachRueckstufungErneut(){change("18000");change("19000");change("19500");change("22000");change("22500");change("25000");change("25001");verify(sender,times(3)).send(any(SimpleMailMessage.class));change("18000");change("22000");verify(sender,times(4)).send(any(SimpleMailMessage.class));}
 @Test void gruenDirektRotUndGrenzueberschreitungEineMailJeWechsel(){change("22000");change("26000");verify(sender,times(2)).send(any(SimpleMailMessage.class));}
 @Test void mailEnthaeltKennzahlenJahrUndAusloeser(){change("25000");var captor=ArgumentCaptor.forClass(SimpleMailMessage.class);verify(sender).send(captor.capture());var m=captor.getValue();assertTrue(m.getSubject().contains("2026"));assertTrue(m.getSubject().contains("Jahresumsatzgrenze"));assertTrue(m.getText().contains("Buchung #42"));assertTrue(m.getText().contains("Zusätzlich erwartet: 25000"));assertArrayEquals(new String[]{"admin@example.org"},m.getTo());assertArrayEquals(new String[]{"cc@example.org"},m.getCc());}
 @Test void devUndTestOhneTestmodusVersendenKeineProduktivenMails(){when(env.isProduction()).thenReturn(false);change("19000");change("22000");change("25000");verifyNoInteractions(sender);}
 @Test void testmodusErsetztAlleEmpfaengerUndEntferntCc(){when(env.isProduction()).thenReturn(false);smtp.setTestMode(true);smtp.setTestRecipient("test@example.org");change("22000");var c=ArgumentCaptor.forClass(SimpleMailMessage.class);verify(sender).send(c.capture());assertArrayEquals(new String[]{"test@example.org"},c.getValue().getTo());assertNull(c.getValue().getCc());assertTrue(c.getValue().getSubject().startsWith("[TEST]"));}
 @Test void ungueltigerTestempfaengerFaelltNichtAufProduktiveAdressenZurueck(){smtp.setTestMode(true);smtp.setTestRecipient("a@example.org,b@example.org");assertThrows(IllegalStateException.class,()->change("22000"));verifyNoInteractions(sender);}
 @Test void deaktiviertVersendetNichts(){config.setWarnmails(false);change("25000");verifyNoInteractions(sender);}
 @Test void smtpAusfallWirdNichtAlsErfolgreichBeobachteteNeueWarnstufeGespeichert(){smtp.setEnabled(false);assertThrows(IllegalStateException.class,()->change("22000"));verify(states,never()).save(any());verifyNoInteractions(sender);}

 @Test void ausfallInEinemJahrWiederholtKeineBereitsGesendeteWarnungEinesAnderenJahres(){
  var first=new UmsatzWarnstand();first.setJahr(2026);first.setStufe(2);stored.add(first);
  when(revenue.jahre()).thenAnswer(i->new TreeSet<>(Set.of(2026,2027)));
  when(revenue.get(eq(2026),any())).thenReturn(data("22000"));when(revenue.get(eq(2027),any())).thenReturn(data("23000"));
  doThrow(new org.springframework.mail.MailSendException("SMTP unavailable")).when(sender).send(any(SimpleMailMessage.class));
  assertThrows(org.springframework.mail.MailSendException.class,()->service.aktualisieren("Buchung #42"));
  verify(sender,times(1)).send(any(SimpleMailMessage.class));assertEquals(2,first.getStufe());verify(states).save(first);
 }

}
