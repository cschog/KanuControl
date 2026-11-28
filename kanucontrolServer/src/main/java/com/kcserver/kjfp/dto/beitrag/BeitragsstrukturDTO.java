package com.kcserver.kjfp.dto.beitrag;

import lombok.Data;

import java.util.List;

@Data
public class BeitragsstrukturDTO {

    private Long id;
    private String name;
    private boolean template;
    private boolean aktiv;

    private List<BeitragsregelDTO> regeln;
}
