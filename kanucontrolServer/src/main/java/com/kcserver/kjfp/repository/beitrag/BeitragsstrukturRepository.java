package com.kcserver.kjfp.repository.beitrag;

import com.kcserver.kjfp.entity.beitraege.Beitragsstruktur;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.Query;

public interface BeitragsstrukturRepository
        extends JpaRepository<Beitragsstruktur, Long> {

    @org.springframework.data.jpa.repository.Lock(jakarta.persistence.LockModeType.PESSIMISTIC_WRITE)
    @Query("select s from Beitragsstruktur s where s.id = :id")
    Optional<Beitragsstruktur> findLockedById(Long id);

    List<Beitragsstruktur> findByTemplateTrue();

    List<Beitragsstruktur> findByTemplateFalse();

    boolean existsByTemplateTrue();

    Optional<Beitragsstruktur> findFirstByTemplateTrue();

    @Query("""
    select distinct b
    from Beitragsstruktur b
    left join fetch b.regeln
    where b.id = :id
""")
    Optional<Beitragsstruktur> findWithRegelnById(Long id);
}