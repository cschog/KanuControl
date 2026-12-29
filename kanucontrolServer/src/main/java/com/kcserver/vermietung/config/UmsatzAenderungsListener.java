package com.kcserver.vermietung.config;

import com.kcserver.core.tenancy.TenantContext;
import com.kcserver.vermietung.service.UmsatzHintergrund;
import lombok.extern.slf4j.Slf4j;
import org.hibernate.event.spi.*;
import org.hibernate.persister.entity.EntityPersister;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.transaction.support.*;
import java.util.*;

/** Observe persisted changes, including dirty checking and background integrations. */
@Slf4j
public class UmsatzAenderungsListener implements PostInsertEventListener,PostUpdateEventListener,PostDeleteEventListener,
 PostCollectionRecreateEventListener,PostCollectionUpdateEventListener,PostCollectionRemoveEventListener {
 private final ObjectProvider<UmsatzHintergrund> service;
 public UmsatzAenderungsListener(ObjectProvider<UmsatzHintergrund> service){this.service=service;}
 @Override public boolean requiresPostCommitHandling(EntityPersister p){return false;}
 @Override public void onPostInsert(PostInsertEvent event){changed(event.getEntity(),event.getId());}
 @Override public void onPostUpdate(PostUpdateEvent event){changed(event.getEntity(),event.getId());}
 @Override public void onPostDelete(PostDeleteEvent event){changed(event.getEntity(),event.getId());}
 @Override public void onPostRecreateCollection(PostCollectionRecreateEvent e){changed(e.getAffectedOwnerOrNull(),e.getAffectedOwnerIdOrNull());}
 @Override public void onPostUpdateCollection(PostCollectionUpdateEvent e){changed(e.getAffectedOwnerOrNull(),e.getAffectedOwnerIdOrNull());}
 @Override public void onPostRemoveCollection(PostCollectionRemoveEvent e){changed(e.getAffectedOwnerOrNull(),e.getAffectedOwnerIdOrNull());}
 public void changed(Object entity,Object id){
  if(entity==null||!TransactionSynchronizationManager.isSynchronizationActive()||TransactionSynchronizationManager.isCurrentTransactionReadOnly())return;
  String type=org.hibernate.Hibernate.getClass(entity).getSimpleName();
  if(!(type.startsWith("Buchung")||Set.of("UmsatzEinstellung","UmsatzPlanung","UmsatzZusatz","Verbrauchskosten","Mietobjekt","Zaehlerstand","VermietungAbrechnung","Mietverhaeltnis").contains(type)))return;
  String tenant=TenantContext.getCurrentTenant();
  if(tenant==null||tenant.isBlank())return;
  var booking=entity instanceof com.kcserver.vermietung.entity.Buchung b?b:
   entity instanceof com.kcserver.vermietung.entity.BuchungFinanzbewegung m?m.getBuchung():
   entity instanceof com.kcserver.vermietung.entity.BuchungVerbrauchskosten v?v.getBuchung():
   entity instanceof com.kcserver.vermietung.entity.BuchungMietbereich p?p.getBuchung():null;
  String trigger=type+" #"+id+(booking==null||entity==booking?"":" (Buchung #"+booking.getId()+")");
  if(entity instanceof com.kcserver.vermietung.entity.UmsatzPlanung plan)trigger+=" (Buchung #"+plan.getBuchungId()+")";
  var registered=TransactionSynchronizationManager.getSynchronizations().stream().filter(s->s instanceof Aenderung).map(s->(Aenderung)s).findFirst();
  if(registered.isPresent()){registered.get().trigger.add(trigger);return;}
  var sync=new Aenderung(tenant);sync.trigger.add(trigger);TransactionSynchronizationManager.registerSynchronization(sync);
 }
 private class Aenderung implements TransactionSynchronization {
  final String tenant;final Set<String> trigger=new LinkedHashSet<>();
  Aenderung(String tenant){this.tenant=tenant;}
  @Override public void afterCommit(){
   try{service.getObject().vormerken(tenant,String.join(", ",trigger));}
   catch(Exception ex){log.error("Umsatzprüfung für Mandant {} konnte nicht eingeplant werden.",tenant,ex);}
  }
 }
}
