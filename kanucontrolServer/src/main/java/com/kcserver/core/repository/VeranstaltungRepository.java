package com.kcserver.core.repository;

import com.kcserver.core.entity.Veranstaltung;
import org.springframework.data.jpa.repository.*;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.Collection;
import java.util.Optional;
import java.util.Set;

@Repository
public interface VeranstaltungRepository extends
        JpaRepository<Veranstaltung, Long>,
        JpaSpecificationExecutor<Veranstaltung> {
    java.util.List<Veranstaltung> findByBeitragsstruktur_Id(Long id);


    @Lock(jakarta.persistence.LockModeType.PESSIMISTIC_WRITE)
    @Query("select v from Veranstaltung v where v.id = :id")
    Optional<Veranstaltung> findByIdForUpdate(@Param("id") Long id);

    java.util.List<Veranstaltung> findByBeschreibungStartingWith(String prefix);

    Optional<Veranstaltung> findByAktivTrue();

    @Query(value="select * from veranstaltung order by beginn_datum desc,id desc limit 1",nativeQuery=true)
    Optional<Veranstaltung> findTopByOrderByBeginnDatumDesc();

    @Query("""
select v
from Veranstaltung v
left join fetch v.verein
left join fetch v.leiter
left join fetch v.unterkunftsart
left join fetch v.verpflegungsmodell
left join fetch v.beitragsstruktur
where v.id = :id
""")
    Optional<Veranstaltung> findByIdWithRelations(Long id);

    @Modifying(clearAutomatically = true, flushAutomatically = true)
    @Query("""
        update Veranstaltung v
           set v.aktiv = false
         where v.aktiv = true
    """)
    int unsetAktiveVeranstaltung();

    @Query("""
select v
from Veranstaltung v
join fetch v.verein
where v.id = :id
""")
    Optional<Veranstaltung> findByIdWithVerein(Long id);

    @Query(value="select * from veranstaltung order by beginn_datum desc,beginn_zeit desc,id desc limit 1",nativeQuery=true)
    Optional<Veranstaltung>
    findTopByOrderByBeginnDatumDescBeginnZeitDesc();

    @Query(value="select * from veranstaltung where id <> :id order by beginn_datum desc,beginn_zeit desc,id desc limit 1",nativeQuery=true)
    Optional<Veranstaltung>
    findTopByIdNotOrderByBeginnDatumDescBeginnZeitDesc(@Param("id") Long id);

    boolean existsByVereinId(Long vereinId);

    @Query("""
    select distinct v.verein.id
    from Veranstaltung v
    where v.verein.id in :vereinIds
""")
    Set<Long> findVeranstalterVereinIds(
            @Param("vereinIds") Collection<Long> vereinIds
    );

    @Query("""
    select v.leiter.id
    from Veranstaltung v
    where v.leiter.id in :personIds
""")
    Set<Long> findLeiterPersonIds(@Param("personIds") Collection<Long> personIds);

    boolean existsByIdAndLeiterId(
            Long veranstaltungId,
            Long personId
    );
}