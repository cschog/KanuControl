package com.kcserver.vermietung.service;

import com.kcserver.core.tenancy.TenantContext;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.stereotype.Service;
import java.util.*;
import java.util.concurrent.Executor;

/** Coalesce committed changes per tenant; never run revenue calculations in the HTTP thread. */
@Service @Slf4j
public class UmsatzHintergrund {
 private final ObjectProvider<UmsatzWarnService> service;
 private final Executor executor;
 private final Map<String,Set<String>> pending=new HashMap<>();
 public UmsatzHintergrund(ObjectProvider<UmsatzWarnService> service,@Qualifier("umsatzExecutor") Executor executor){this.service=service;this.executor=executor;}
 public void vormerken(String tenant,String trigger){
  synchronized(pending){
   var existing=pending.get(tenant);
   if(existing!=null){existing.add(trigger);return;}
   var triggers=new LinkedHashSet<String>();triggers.add(trigger);pending.put(tenant,triggers);
   try{executor.execute(()->bearbeiten(tenant));}
   catch(RuntimeException ex){pending.remove(tenant);log.error("Umsatzprüfung für {} konnte nicht eingeplant werden. Nächste Änderung versucht erneut.",tenant,ex);}
  }
 }
 private void bearbeiten(String tenant){
  String previous=TenantContext.getCurrentTenant();TenantContext.setCurrentTenant(tenant);
  try{
   while(true){
    String triggers;
    synchronized(pending){var entries=pending.get(tenant);if(entries.isEmpty()){pending.remove(tenant);return;}triggers=String.join(", ",entries);entries.clear();}
    try{service.getObject().aktualisieren(triggers);}
    catch(Exception ex){log.error("Umsatzprüfung für {} fehlgeschlagen. Nächste Änderung versucht erneut.",tenant,ex);}
   }
  }finally{if(previous==null)TenantContext.clear();else TenantContext.setCurrentTenant(previous);}
 }
}
