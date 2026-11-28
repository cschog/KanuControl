package com.kcserver.vermietung.service;
import com.kcserver.vermietung.repository.BuchungRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import java.util.List;
@Service @RequiredArgsConstructor
public class JahresmietstatusService {
 private final BuchungRepository buchungen;
 private final BuchungFinanzenService finanzen;
 @Transactional(readOnly=true) public List<Long> kandidaten(){return buchungen.findAll().stream().filter(Jahresmietlogik::automatisch).map(b->b.getId()).toList();}
 @Transactional public void aktualisiere(Long id){buchungen.findLockedById(id).ifPresent(finanzen::aktualisiereJahresstatus);}
}
