package com.kcserver.kjfp.mapper;

import com.kcserver.core.dto.person.PersonRefDTO;
import com.kcserver.core.dto.verein.VereinDTO;
import com.kcserver.core.entity.Person;
import com.kcserver.core.entity.Verein;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;
import org.mapstruct.MappingTarget;
import org.mapstruct.ReportingPolicy;
import com.kcserver.core.dto.verein.VereinRefDTO;
import org.mapstruct.InheritConfiguration;
import org.mapstruct.Named;

@Mapper(componentModel = "spring", unmappedTargetPolicy = ReportingPolicy.ERROR)
public interface VereinMapper {

    @Mapping(source = "kontoinhaber.id", target = "kontoinhaberId")
    @Mapping(source = "kontoinhaber", target = "kontoinhaber")
    @Mapping(source = "countryCode", target = "countryCode")
    @Mapping(source = "schutzkonzept", target = "schutzkonzept")
    @Mapping(source = "hausverein", target = "hausverein")
    @Mapping(
            expression = "java(verein.getMitglieder() != null ? verein.getMitglieder().size() : 0)",
            target = "mitgliederCount"
    )
    @Mapping(target = "dataStatus", ignore = true)
    VereinDTO toDTO(Verein verein);

    @Named("toDTOWithoutMitgliederCount")
    @InheritConfiguration(name = "toDTO")
    @Mapping(target = "mitgliederCount", ignore = true)
    VereinDTO toDTOWithoutMitgliederCount(Verein verein);

    @Mapping(target = "email", ignore = true)
    @Mapping(target = "id", ignore = true)
    @Mapping(target = "kontoinhaber", ignore = true)
    @Mapping(target = "bic", source = "bic")
    @Mapping(target = "schutzkonzept", source = "schutzkonzept")
    @Mapping(target = "countryCode", source = "countryCode")
    @Mapping(target = "mitglieder", ignore = true)
    @Mapping(target = "vermietungZusammengefuehrtIn", ignore = true)
    @Mapping(target = "kjfpVerein", ignore = true)
    @Mapping(target = "hausverein", ignore = true)
    Verein toEntity(VereinDTO dto);

    @Named("toRefDTO")
    @Mapping(target = "id", source = "id")
    @Mapping(target = "name", source = "name")
    @Mapping(target = "abk", source = "abk")
    @Mapping(target = "ort", source = "ort")
    @Mapping(target = "countryCode", source = "countryCode")
    VereinRefDTO toRefDTO(Verein verein);

    @Mapping(target = "email", ignore = true)
    @Mapping(target = "id", ignore = true)
    @Mapping(target = "kontoinhaber", ignore = true)
    @Mapping(target = "bic", source = "bic")
    @Mapping(target = "schutzkonzept", source = "schutzkonzept")
    @Mapping(target = "countryCode", source = "countryCode")
    @Mapping(target = "mitglieder", ignore = true)
    @Mapping(target = "vermietungZusammengefuehrtIn", ignore = true)
    @Mapping(target = "kjfpVerein", ignore = true)
    @Mapping(target = "hausverein", ignore = true)
    void updateFromDTO(VereinDTO dto, @MappingTarget Verein verein);

    default PersonRefDTO map(Person person) {
        if (person == null) return null;
        PersonRefDTO dto = new PersonRefDTO();
        dto.setId(person.getId());
        dto.setName(person.getName());
        dto.setVorname(person.getVorname());
        return dto;
    }
}
