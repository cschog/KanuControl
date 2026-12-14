package com.kcserver.vermietung.service;
import com.kcserver.core.tenancy.TenantContext;
import org.junit.jupiter.api.*;
import org.springframework.beans.factory.ObjectProvider;
import java.util.*;
import java.util.concurrent.*;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;
class UmsatzHintergrundTest {
 @AfterEach void clear(){TenantContext.clear();}
 @Test void speichernWartetNichtAufPruefungUndMandantenBleibenGetrennt() throws Exception {
  var provider=mock(ObjectProvider.class);var warn=mock(UmsatzWarnService.class);when(provider.getObject()).thenReturn(warn);
  var worker=Executors.newSingleThreadExecutor();var started=new CountDownLatch(1);var release=new CountDownLatch(1);
  try{
   doAnswer(i->{assertEquals("club_a",TenantContext.getCurrentTenant());started.countDown();assertTrue(release.await(5,TimeUnit.SECONDS));return null;}).when(warn).aktualisieren("erste Änderung");
   var background=new UmsatzHintergrund(provider,worker);TenantContext.setCurrentTenant("request_tenant");
   background.vormerken("club_a","erste Änderung");assertTrue(started.await(5,TimeUnit.SECONDS));
   assertEquals("request_tenant",TenantContext.getCurrentTenant());background.vormerken("club_a","zweite Änderung");background.vormerken("club_a","dritte Änderung");
   release.countDown();worker.shutdown();assertTrue(worker.awaitTermination(5,TimeUnit.SECONDS));
   verify(warn).aktualisieren("erste Änderung");verify(warn).aktualisieren("zweite Änderung, dritte Änderung");verifyNoMoreInteractions(warn);
  }finally{release.countDown();worker.shutdownNow();}
 }
 @Test void fehlerBlockiertKeineNaechstenAenderungenUndWorkerKontextWirdAufgeraeumt(){
  var queue=new ArrayList<Runnable>();var provider=mock(ObjectProvider.class);var warn=mock(UmsatzWarnService.class);when(provider.getObject()).thenReturn(warn);
  var background=new UmsatzHintergrund(provider,queue::add);
  doThrow(new IllegalStateException("SMTP unavailable")).when(warn).aktualisieren("fehler");
  background.vormerken("club_a","fehler");background.vormerken("club_b","ok");assertEquals(2,queue.size());verifyNoInteractions(warn);
  TenantContext.setCurrentTenant("worker_previous");queue.removeFirst().run();assertEquals("worker_previous",TenantContext.getCurrentTenant());
  doAnswer(i->{assertEquals("club_b",TenantContext.getCurrentTenant());return null;}).when(warn).aktualisieren("ok");queue.removeFirst().run();
  background.vormerken("club_a","erneut");queue.removeFirst().run();verify(warn).aktualisieren("erneut");assertEquals("worker_previous",TenantContext.getCurrentTenant());
 }
}
