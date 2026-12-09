package com.nigma.gymwise.GymWise;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.nigma.gymwise.GymWise.domain.model.UserProfile;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.time.LocalDate;

import static org.junit.jupiter.api.Assertions.*;

class GymWiseApplicationTests {

    private final ObjectMapper objectMapper = new ObjectMapper().findAndRegisterModules();

    @Test
    @DisplayName("Seguridad de serialización: UserProfile nunca expone passwordUser al serializar a JSON, pero sí permite deserializarlo en registro/login")
    void passwordUserShouldBeWriteOnlyInJsonSerialization() throws Exception {
        UserProfile profile = new UserProfile(
                1, 1, "1020304050", "Henry", "Castro",
                LocalDate.of(1999, 1, 15), "henry@gymwise.com",
                "3001112233", "$2a$10$secretBcryptHashValue", 1, null, "Masculino"
        );

        String serializedJson = objectMapper.writeValueAsString(profile);
        assertFalse(serializedJson.contains("passwordUser"), "El campo passwordUser no debe incluirse en respuestas JSON");
        assertFalse(serializedJson.contains("$2a$10$secretBcryptHashValue"), "El hash BCrypt jamás debe filtrarse al cliente");

        String incomingJson = """
                {
                  "idDocumentType": 1,
                  "nDocument": "1020304050",
                  "nameUser": "Henry",
                  "lastName": "Castro",
                  "email": "henry@gymwise.com",
                  "phoneNumber": "3001112233",
                  "passwordUser": "MiClaveSecreta123",
                  "idRol": 3,
                  "gender": "Masculino"
                }
                """;
        UserProfile deserialized = objectMapper.readValue(incomingJson, UserProfile.class);
        assertEquals("MiClaveSecreta123", deserialized.getPasswordUser(), "WRITE_ONLY debe permitir deserializar la contraseña entrante");
    }

}
