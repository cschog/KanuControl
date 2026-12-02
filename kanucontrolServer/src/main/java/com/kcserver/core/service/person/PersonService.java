package com.kcserver.core.service.person;

import com.kcserver.core.dto.person.*;
import com.kcserver.kjfp.dto.common.ScrollResponse;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;

import java.time.LocalDate;
import java.util.List;

public interface PersonService {

    /* =========================
       LIST
       ========================= */
    ScrollResponse<PersonListDTO> scroll(
            String cursorName,
            String cursorVorname,
            Long cursorId,
            int size,
            PersonSearchCriteria criteria
    );

    Page<PersonListDTO> getAll(Pageable pageable);

    List<PersonListDTO> getAll(Sort sort, PersonSearchCriteria criteria);
    /* =========================
       DETAIL
       ========================= */
    PersonDetailDTO getPersonDetail(long id);

    /* =========================
       CREATE / UPDATE / DELETE
       ========================= */
    PersonDetailDTO createPerson(PersonSaveDTO dto);

    /** Only the reviewed import may explicitly confirm a duplicate. */
    PersonDetailDTO createImportedPerson(PersonSaveDTO dto, boolean confirmedDuplicate);

    /** Update personal fields without synchronizing/deleting memberships. */
    PersonDetailDTO updateImportedPerson(long id, PersonSaveDTO dto);

    PersonDetailDTO updatePerson(long id, PersonSaveDTO dto);

    void deletePerson(long id);

    BulkDeleteResultDTO deletePersons(List<Long> ids);

    /* =========================
       SEARCH
       ========================= */
    Page<PersonListDTO> searchList(PersonSearchCriteria criteria, Pageable pageable);

    List<PersonRefDTO> searchRefList(
            String search,
            boolean nurLeiter,
            LocalDate stichtag
    );

    List<PersonRefDTO> searchVermietungRefList(String search);
}
