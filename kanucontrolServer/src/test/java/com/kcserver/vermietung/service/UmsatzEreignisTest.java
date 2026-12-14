package com.kcserver.vermietung.service;
import com.kcserver.core.tenancy.TenantContext;
import com.kcserver.vermietung.config.UmsatzAenderungsListener;
import com.kcserver.vermietung.entity.*;
import org.junit.jupiter.api.*;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.transaction.support.*;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;
class UmsatzEreignisTest {
 ObjectProvider<UmsatzHintergrund> provider=mock(ObjectProvider.class);UmsatzHintergrund service=mock(UmsatzHintergrund.class);
 @BeforeEach void setup(){when(provider.getObject()).thenReturn(service);TenantContext.setCurrentTenant("club_a");TransactionSynchronizationManager.initSynchronization();}
 @AfterEach void clear(){if(TransactionSynchronizationManager.isSynchronizationActive())TransactionSynchronizationManager.clearSynchronization();TransactionSynchronizationManager.setCurrentTransactionReadOnly(false);TenantContext.clear();}
 @Test void eineNeuberechnungNachCommitProTransaktionMitUrspruenglichemMandanten(){
  var listener=new UmsatzAenderungsListener(provider);listener.changed(new Buchung(),42L);listener.changed(new BuchungFinanzbewegung(),1L);listener.changed(new BuchungVerbrauchskosten(),1L);assertEquals(1,TransactionSynchronizationManager.getSynchronizations().size());verifyNoInteractions(service);
  TenantContext.setCurrentTenant("club_b");var callback=TransactionSynchronizationManager.getSynchronizations().getFirst();

  callback.afterCommit();verify(service).vormerken(eq("club_a"),contains("Buchung #42"));assertEquals("club_b",TenantContext.getCurrentTenant());
 }
 @Test void rollbackVersendetKeineMailUndAendertKeineWarnstaende(){var l=new UmsatzAenderungsListener(provider);l.changed(new Buchung(),1L);TransactionSynchronizationManager.getSynchronizations().forEach(s->s.afterCompletion(TransactionSynchronization.STATUS_ROLLED_BACK));verifyNoInteractions(service);}
 @Test void keinRekursionsereignisFuerWarnstaendeUndKeineMandantenloseBerechnung(){var l=new UmsatzAenderungsListener(provider);l.changed(new UmsatzWarnstand(),2026);assertTrue(TransactionSynchronizationManager.getSynchronizations().isEmpty());TenantContext.clear();l.changed(new Buchung(),1L);assertTrue(TransactionSynchronizationManager.getSynchronizations().isEmpty());}
 @Test void fehlerDerWarnungAendertErfolgreicheBuchungNichtUndStelltKontextWiederHer(){var l=new UmsatzAenderungsListener(provider);l.changed(new Buchung(),1L);doThrow(new IllegalStateException("SMTP unavailable")).when(service).vormerken(any(),any());assertDoesNotThrow(()->TransactionSynchronizationManager.getSynchronizations().getFirst().afterCommit());assertEquals("club_a",TenantContext.getCurrentTenant());}
}
