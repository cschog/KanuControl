package com.kcserver.vermietung.service;
import com.kcserver.vermietung.entity.VermietungHausregeln;
import com.kcserver.vermietung.repository.*;
import java.util.Optional;
import static org.mockito.Mockito.*;
public final class HausregelnTestdaten {
 private HausregelnTestdaten() {}
 public static HausregelnService service(){return service("https://verein.example/regeln");}
 public static HausregelnService service(String url){
  var repository=mock(VermietungHausregelnRepository.class);var h=new VermietungHausregeln();h.setHausregelnUrl(url);
  when(repository.findById(1L)).thenReturn(Optional.of(h));return new HausregelnService(repository,mock(HomepageAnbindungRepository.class));
 }
}
