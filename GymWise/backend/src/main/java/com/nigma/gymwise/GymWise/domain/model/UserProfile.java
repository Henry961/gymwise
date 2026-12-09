package com.nigma.gymwise.GymWise.domain.model;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDate;

import com.fasterxml.jackson.annotation.JsonProperty;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

@Data
@AllArgsConstructor
@NoArgsConstructor
public class UserProfile {

    private Integer idUser;

    @NotNull(message = "El tipo de documento es obligatorio")
    private Integer idDocumentType;

    @JsonProperty("nDocument")
    @NotBlank(message = "El número de documento no puede estar vacío")
    @Size(min = 6, max = 15, message = "El documento debe tener entre 6 y 15 caracteres")
    @jakarta.validation.constraints.Pattern(regexp = "^[0-9]+$", message = "El documento solo debe contener números")
    private String nDocument;

    @NotBlank(message = "El nombre no puede estar vacío")
    @jakarta.validation.constraints.Pattern(regexp = "^[a-zA-ZáéíóúÁÉÍÓÚñÑ\\s]+$", message = "El nombre solo debe contener letras")
    private String nameUser;

    @NotBlank(message = "El apellido no puede estar vacío")
    @jakarta.validation.constraints.Pattern(regexp = "^[a-zA-ZáéíóúÁÉÍÓÚñÑ\\s]+$", message = "El apellido solo debe contener letras")
    private String lastName;

    private LocalDate birthdate;

    @NotBlank(message = "El email no puede estar vacío")
    @Email(message = "El formato del email no es válido")
    private String email;

    @NotBlank(message = "El número de teléfono no puede estar vacío")
    @Size(min = 10, max = 15, message = "El teléfono debe tener entre 10 y 15 dígitos")
    @jakarta.validation.constraints.Pattern(regexp = "^[0-9]+$", message = "El teléfono solo debe contener números")
    private String phoneNumber;

    @JsonProperty(access = JsonProperty.Access.WRITE_ONLY)
    @NotBlank(message = "La contraseña no puede estar vacía")
    @Size(min = 6, message = "La contraseña debe tener al menos 6 caracteres")
    private String passwordUser;

    @NotNull(message = "El rol es obligatorio")
    private Integer idRol;

    private String urlImg;

    @NotBlank(message = "El género es obligatorio")
    private String gender;

}
