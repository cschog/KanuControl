package com.kcserver.vermietung.service;
import com.kcserver.vermietung.config.*;
import com.kcserver.vermietung.entity.*;
import com.kcserver.vermietung.repository.*;
import com.kcserver.vermietung.dto.UmsatzDTO;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.*;
import java.util.*;

/** One independently committed warning transition per tenant and year. */
@Service @RequiredArgsConstructor
public class UmsatzWarnJahrService {
 private final UmsatzService umsatz;
 private final UmsatzEinstellungRepository configs;
 private final UmsatzWarnstandRepository states;
 private final HausmeisterBerichtFreigabe environment;
 private final SmtpMailProperties smtp;
 private final ObjectProvider<JavaMailSender> senders;
 @Transactional(propagation=Propagation.REQUIRES_NEW)
 public void aktualisieren(int year,String ausloeser){
  var config=configs.lock();
  var data=umsatz.get(year,config);int next=UmsatzBerechnung.stufe(data.prognose(),config);
  var state=states.findById(year).orElseGet(UmsatzWarnstand::new);int previous=state.getStufe();
  if(next>previous&&config.isWarnmails())senden(config,data,previous,next,ausloeser);
  state.setJahr(year);state.setStufe(next);states.save(state);
 }
 void senden(UmsatzEinstellung c,UmsatzDTO d,int vorher,int nachher,String trigger){
  // Match the existing independent runtime/profile gate; test mode never uses production recipients.
  if(!environment.isProduction()&&!smtp.isTestMode())return;
  if(!smtp.isEnabled())throw new IllegalStateException("Umsatzwarnmails sind aktiviert, aber SMTP ist deaktiviert.");
  var sender=senders.getIfAvailable();if(sender==null)throw new IllegalStateException("SMTP ist für Umsatzwarnmails nicht verfügbar.");
  var mail=new SimpleMailMessage();mail.setFrom(smtp.getFrom());
  if(smtp.isTestMode())mail.setTo(smtp.requireTestRecipient());
  else{mail.setTo(UmsatzService.adressen(c.getEmpfaenger()));var cc=UmsatzService.adressen(c.getCc());if(cc.length>0)mail.setCc(cc);}
  mail.setSubject((smtp.isTestMode()?"[TEST] ":"")+"Umsatzampel "+d.jahr()+": "+UmsatzBerechnung.status(vorher)+" → "+d.status()+(d.grenzwarnung()?" · Jahresumsatzgrenze erreicht/überschritten":""));
  mail.setText("Kalenderjahr: "+d.jahr()+"\nBisher: "+UmsatzBerechnung.status(vorher)+" (Warnstufe "+vorher+")\nNeu: "+d.status()+" (Warnstufe "+nachher+")"
   +"\nTatsächlicher Leistungsumsatz: "+d.vereinnahmt()+" €\nZusätzlich erwartet: "+d.erwartet()+" €\nJahresprognose: "+d.prognose()+" €\nVerbleibender Spielraum: "+d.spielraum()+" €"
   +"\nAuslöser: "+trigger+"\n\nDatenhinweise:\n"+String.join("\n",d.hinweise())+"\n\nEs wurden keine Buchungskanäle gesperrt.");
  sender.send(mail);
 }
}
