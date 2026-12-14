package com.kcserver.vermietung.service;
import com.kcserver.vermietung.repository.UmsatzWarnstandRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.*;

/** No booking or channel writes. Independent year transactions survive failures in another year. */
@Service @RequiredArgsConstructor
public class UmsatzWarnService {
 private final UmsatzService umsatz;
 private final UmsatzWarnstandRepository states;
 private final UmsatzWarnJahrService jahreswarnung;
 @Transactional(propagation=Propagation.NOT_SUPPORTED)
 public void aktualisieren(String ausloeser){
  var years=umsatz.jahre();states.findAll().forEach(s->years.add(s.getJahr()));
  RuntimeException failure=null;
  for(int year:years){
   try{jahreswarnung.aktualisieren(year,ausloeser);}
   catch(RuntimeException ex){if(failure==null)failure=ex;else failure.addSuppressed(ex);}
  }
  if(failure!=null)throw failure;
 }
}
