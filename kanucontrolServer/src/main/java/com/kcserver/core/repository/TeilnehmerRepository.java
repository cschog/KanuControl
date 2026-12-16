package com.kcserver.core.repository;

import com.kcserver.core.entity.Person;
import com.kcserver.core.entity.Teilnehmer;
import com.kcserver.core.entity.Veranstaltung;
import com.kcserver.core.enumtype.TeilnehmerRolle;
import org.springframework.data.domain.Page;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import org.springframework.data.domain.Pageable;

public interface TeilnehmerRepository extends JpaRepository<Teilnehmer, Long>,
        JpaSpecificationExecutor<Teilnehmer> {

    Page<Teilnehmer> findByVeranstaltungId(Long veranstaltungId, Pageable pageable);

    /* =========================================================
       SEARCH (UI LIST)
       ========================================================= */
    @Query("""
    SELECT t
    FROM Teilnehmer t
    JOIN t.person p
    WHERE t.veranstaltung.id = :veranstaltungId
    AND t.kjfpZugeordnet = true
    AND (
        :search IS NULL
        OR :search = ''
        OR LOWER(p.name) LIKE LOWER(CONCAT('%', :search, '%'))
        OR LOWER(p.vorname) LIKE LOWER(CONCAT('%', :search, '%'))
    )
    ORDER BY p.name, p.vorname
    """)
    List<Teilnehmer> search(Long veranstaltungId, String search);

    /* =========================================================
       SEARCH REF (Autocomplete)
       ========================================================= */
    @Query("""
    SELECT DISTINCT t
    FROM Teilnehmer t
    JOIN FETCH t.person p
    LEFT JOIN FETCH p.mitgliedschaften m
    LEFT JOIN FETCH m.verein
    WHERE t.veranstaltung.id = :veranstaltungId
    AND t.kjfpZugeordnet = true
    AND (
        :search IS NULL
        OR :search = ''
        OR LOWER(p.name) LIKE LOWER(CONCAT('%', :search, '%'))
        OR LOWER(p.vorname) LIKE LOWER(CONCAT('%', :search, '%'))
    )
    ORDER BY p.name, p.vorname
    """)
    List<Teilnehmer> searchRef(Long veranstaltungId, String search);

    @Query("""
SELECT DISTINCT t
FROM Teilnehmer t
JOIN FETCH t.person p
LEFT JOIN FETCH p.mitgliedschaften m
LEFT JOIN FETCH m.verein
WHERE t.veranstaltung.id = :veranstaltungId
AND t.finanzGruppe IS NULL
AND (
    :search IS NULL
    OR :search = ''
    OR LOWER(p.name) LIKE LOWER(CONCAT('%', :search, '%'))
    OR LOWER(p.vorname) LIKE LOWER(CONCAT('%', :search, '%'))
    OR LOWER(CONCAT(p.vorname, ' ', p.name)) LIKE LOWER(CONCAT('%', :search, '%'))
    OR LOWER(CONCAT(p.name, ' ', p.vorname)) LIKE LOWER(CONCAT('%', :search, '%'))
)
ORDER BY p.name, p.vorname
""")
    List<Teilnehmer> searchOhneFinanzgruppe(Long veranstaltungId, String search);

    /* =========================================================
       AVAILABLE
       ========================================================= */

    @Query("""
SELECT DISTINCT p
FROM Person p
LEFT JOIN p.mitgliedschaften m
LEFT JOIN m.verein v
WHERE p.kjfpSichtbar = true
AND
    (:verein IS NULL OR :verein = ''
        OR LOWER(v.abk) LIKE LOWER(CONCAT('%', :verein, '%'))
    )
AND (
    :aktiv IS NULL
    OR p.aktiv = :aktiv
)
AND NOT EXISTS (
    SELECT 1 FROM Teilnehmer t
    WHERE t.person = p
    AND t.veranstaltung.id = :veranstaltungId
)
AND (
    (:search IS NULL OR :search = '')
    OR (
        LOWER(p.name) LIKE LOWER(CONCAT('%', :search, '%'))
        OR LOWER(p.vorname) LIKE LOWER(CONCAT('%', :search, '%'))
        OR LOWER(CONCAT(p.vorname, ' ', p.name)) LIKE LOWER(CONCAT('%', :search, '%'))
        OR LOWER(CONCAT(p.name, ' ', p.vorname)) LIKE LOWER(CONCAT('%', :search, '%'))
    )
)
""")
    Page<Person> findAvailable(
            @Param("veranstaltungId") Long veranstaltungId,
            @Param("search") String search,
            @Param("verein") String verein,
            @Param("aktiv") Boolean aktiv,
            Pageable pageable
    );


    @Query("""
SELECT p
FROM Person p
WHERE p.kjfpSichtbar = true
AND (
    :search IS NULL OR :search = ''
    OR LOWER(p.name) LIKE LOWER(CONCAT('%', :search, '%'))
    OR LOWER(p.vorname) LIKE LOWER(CONCAT('%', :search, '%'))
    OR LOWER(CONCAT(p.vorname, ' ', p.name)) LIKE LOWER(CONCAT('%', :search, '%'))
    OR LOWER(CONCAT(p.name, ' ', p.vorname)) LIKE LOWER(CONCAT('%', :search, '%'))
)
AND NOT EXISTS (
    SELECT 1 FROM Teilnehmer t
    WHERE t.person = p
    AND t.veranstaltung.id = :veranstaltungId
)
ORDER BY p.name, p.vorname
""")
    List<Person> findAvailable(Long veranstaltungId, String search);

    /* =========================================================
       ASSIGNED
       ========================================================= */
    @Query("""
SELECT t
FROM Teilnehmer t
JOIN t.person p
LEFT JOIN p.mitgliedschaften m
LEFT JOIN m.verein v
WHERE t.veranstaltung.id = :veranstaltungId
AND (
    :search IS NULL OR :search = ''
    OR LOWER(p.name) LIKE LOWER(CONCAT('%', :search, '%'))
    OR LOWER(p.vorname) LIKE LOWER(CONCAT('%', :search, '%'))
    OR LOWER(CONCAT(p.vorname, ' ', p.name)) LIKE LOWER(CONCAT('%', :search, '%'))
    OR LOWER(CONCAT(p.name, ' ', p.vorname)) LIKE LOWER(CONCAT('%', :search, '%'))
)
AND (
    :verein IS NULL OR :verein = ''
    OR LOWER(v.abk) LIKE LOWER(CONCAT('%', :verein, '%'))
)
ORDER BY p.name, p.vorname, t.id
""")
    Page<Teilnehmer> findAssignedWithPerson(
            Long veranstaltungId,
            String search,
            String verein,
            Pageable pageable
    );


    @Query("""
    SELECT t
    FROM Teilnehmer t
    JOIN FETCH t.person p
    WHERE t.veranstaltung.id = :veranstaltungId
    AND t.kjfpZugeordnet = true
    ORDER BY p.name, p.vorname
    """)
    List<Teilnehmer> findAllWithPerson(Long veranstaltungId);

    @Query("""
    SELECT t FROM Teilnehmer t JOIN FETCH t.person p
    WHERE t.veranstaltung.id = :veranstaltungId AND t.kjfpZugeordnet = true
    ORDER BY p.name, p.vorname
    """)
    List<Teilnehmer> findAllKjfpWithPerson(Long veranstaltungId);

    @Query("""
    SELECT DISTINCT t
    FROM Teilnehmer t
    JOIN FETCH t.person p
    LEFT JOIN FETCH p.mitgliedschaften m
    LEFT JOIN FETCH m.verein
    WHERE t.veranstaltung.id = :veranstaltungId
    ORDER BY p.name, p.vorname
    """)
    List<Teilnehmer> findAllForDatenkontrolle(
            Long veranstaltungId
    );


    /* =========================================================
       BUSINESS
       ========================================================= */
    boolean existsByVeranstaltungAndPerson(Veranstaltung veranstaltung, Person person);

    Optional<Teilnehmer> findByVeranstaltungAndPerson(Veranstaltung veranstaltung, Person person);

    Optional<Teilnehmer> findByVeranstaltungAndRolle(Veranstaltung veranstaltung, TeilnehmerRolle rolle);

    Optional<Teilnehmer> findByVeranstaltungIdAndPersonId(Long veranstaltungId, Long personId);

    /* =========================================================
       DELETE
       ========================================================= */
    @Modifying
    @Query("""
        delete from Teilnehmer t
         where t.veranstaltung.id = :veranstaltungId
           and t.person.id in :personIds
    """)
    void deleteByVeranstaltungIdAndPersonIds(Long veranstaltungId, List<Long> personIds);

    void deleteByPersonId(Long personId);

    List<Teilnehmer> findByVeranstaltungIdAndFinanzGruppeIsNull(Long veranstaltungId);

    /* =========================================================
   COUNTS
   ========================================================= */
    long countByVeranstaltungId(Long veranstaltungId);

    /* =========================================================
   FIND SINGLE
   ========================================================= */
    Optional<Teilnehmer> findByIdAndVeranstaltung_Id(Long id, Long veranstaltungId);

    /* =========================================================
   FINANZ CHECK
   ========================================================= */
    boolean existsByFinanzGruppe_Id(Long gruppeId);

    /* =========================================================
   BUSINESS CHECK (Leiter)
   ========================================================= */
    @Query("""
select count(t) > 0
from Teilnehmer t
where t.veranstaltung.id = :veranstaltungId
  and (t.rolle is null or t.rolle <> :leiter)
""")
    boolean existsNonLeiter(
            Long veranstaltungId,
            TeilnehmerRolle leiter
    );

    long countByVeranstaltungIdAndRolle(Long veranstaltungId, TeilnehmerRolle rolle);

    long countByVeranstaltungIdAndRolleIsNull(Long veranstaltungId);

    @Query("""

select count(t)
from Teilnehmer t
join t.person p
where t.veranstaltung.id = :veranstaltungId
and t.rolle is null
and p.geburtsdatum is not null
and p.geburtsdatum between :maxGeburtsdatum and :minGeburtsdatum
""")
    long countFoerderfaehigeTeilnehmer(
            @Param("veranstaltungId") Long veranstaltungId,
            @Param("minGeburtsdatum") LocalDate minGeburtsdatum,
            @Param("maxGeburtsdatum") LocalDate maxGeburtsdatum
    );

    @Query("""
select t
from Teilnehmer t
join fetch t.person p
where t.veranstaltung.id = :veranstaltungId
order by p.name, p.vorname
""")
    List<Teilnehmer> findAllReisekostenKandidaten(
            Long veranstaltungId
    );

    @Query("""
select count(r) > 0
from Reisekostenabrechnung r
where r.veranstaltung.id = :veranstaltungId
and (
    r.fahrer.id = :personId
    or exists (
        select 1
        from FahrtabschnittMitfahrer m
        where m.fahrtabschnitt.abrechnung = r
        and m.person.id = :personId
    )
)
and (
    :abrechnungId is null
    or r.id <> :abrechnungId
)
""")
    boolean isPersonBereitsFahrzeugZugeordnet(
            Long veranstaltungId,
            Long personId,
            Long abrechnungId
    );

    @Query("""
select t
from Teilnehmer t
join fetch t.veranstaltung v
where t.person.id = :personId
order by v.beginnDatum, v.name
""")
    List<Teilnehmer> findByPersonIdWithVeranstaltung(Long personId);

    List<Teilnehmer> findByPersonId(Long personId);

    @Query("""
    select distinct t.person.id
    from Teilnehmer t
    where t.person.id in :personIds
""")
    List<Long> findPersonIdsByPersonIds(
            @Param("personIds") List<Long> personIds
    );

    @Modifying
    @Query("""
delete from Teilnehmer t
where t.veranstaltung.id = :veranstaltungId
""")
    void deleteByVeranstaltungId(Long veranstaltungId);

    List<Teilnehmer> findAllByFinanzGruppe_Id(Long finanzGruppeId);
}
