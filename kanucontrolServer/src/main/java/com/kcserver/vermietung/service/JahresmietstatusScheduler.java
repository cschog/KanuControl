package com.kcserver.vermietung.service;
import com.kcserver.core.tenancy.TenantContext;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import java.time.*;
@Component @RequiredArgsConstructor @Slf4j
public class JahresmietstatusScheduler {
 private final JdbcTemplate jdbc;
 private final JahresmietstatusService status;
 private final MietverhaeltnisService vertraege;
 @org.springframework.context.event.EventListener(org.springframework.boot.context.event.ApplicationReadyEvent.class)
 @Scheduled(cron="0 1 0 * * *",zone="Europe/Berlin")
 public void aktualisieren(){
  String vorher=TenantContext.getCurrentTenant();
  try{
   for(String tenant:jdbc.queryForList("select distinct table_schema from information_schema.tables where table_name='buchung' and table_schema ~ '^[a-z]{3,5}_[a-z0-9_]+$' order by table_schema",String.class)){
    TenantContext.setCurrentTenant(tenant);
    try{
     for(Long id:vertraege.aktiveIds())try{vertraege.erzeuge(id,LocalDate.now(ZoneId.of("Europe/Berlin")).getYear());}catch(RuntimeException e){log.warn("Jahresperiode für Mietverhältnis {} in {} nicht erzeugt",id,tenant,e);}
     for(Long id:status.kandidaten())try{status.aktualisiere(id);}catch(RuntimeException e){log.warn("Jahresmietstatus für Buchung {} in {} nicht aktualisiert",id,tenant,e);}
    }catch(RuntimeException e){log.warn("Jahresmieten in {} nicht aktualisiert",tenant,e);}finally{TenantContext.clear();}
   }
  }finally{if(vorher==null)TenantContext.clear();else TenantContext.setCurrentTenant(vorher);}
 }
}
