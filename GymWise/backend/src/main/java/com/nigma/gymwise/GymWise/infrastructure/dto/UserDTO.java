package com.nigma.gymwise.GymWise.infrastructure.dto;

import jakarta.validation.constraints.NotBlank;

public record UserDTO(
        @NotBlank(message = "El nombre de usuario no puede estar vacío")
        String username,
        
        @NotBlank(message = "La contraseña no puede estar vacía")
        String password
) {
}
