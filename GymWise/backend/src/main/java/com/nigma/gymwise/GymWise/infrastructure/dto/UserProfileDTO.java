package com.nigma.gymwise.GymWise.infrastructure.dto;

import com.fasterxml.jackson.annotation.JsonProperty;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;
import java.time.LocalDate;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class UserProfileDTO {
    private Integer idUser;
    private Integer idDocumentType;
    private String nDocument;
    private String nameUser;
    private String lastName;
    private LocalDate birthdate;
    private String email;
    private String phoneNumber;
    @JsonProperty(access = JsonProperty.Access.WRITE_ONLY)
    private String passwordUser;
    private Integer idRol;
    private String urlImg;
    private String gender;
}
