package com.nigma.gymwise.GymWise;

import com.nigma.gymwise.GymWise.domain.model.UserProfile;
import com.nigma.gymwise.GymWise.infrastructure.jwt.JWTGenerator;
import com.nigma.gymwise.GymWise.infrastructure.jwt.JWTValidate;
import io.jsonwebtoken.Claims;
import jakarta.servlet.http.HttpServletRequest;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import tools.jackson.databind.ObjectMapper;
import tools.jackson.databind.json.JsonMapper;

import java.time.LocalDate;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class GymWiseApplicationTests {

    private final ObjectMapper objectMapper = JsonMapper.builder().findAndAddModules().build();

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

    @Test
    @DisplayName("Seguridad JWT (JJWT 0.13 + Java 25): Genera y valida tokens HS512 preservando claims de rol, nombre e ID")
    void jwtShouldGenerateAndValidateTokenOnJava25() {
        String testSecret = "GymWise_Super_Secret_HS512_Key_For_Java25_SpringBoot4_Validation_Test_2026!";
        SecurityContextHolder.getContext().setAuthentication(
                new UsernamePasswordAuthenticationToken("socio@gymwise.com", null, List.of(new SimpleGrantedAuthority("ROLE_3")))
        );
        try {
            JWTGenerator generator = new JWTGenerator(testSecret);
            String bearerToken = generator.getToken("socio@gymwise.com", "Carlos Socio", "https://img.test/a.jpg", 42);

            assertTrue(bearerToken.startsWith("Bearer "));

            MockHttpServletRequest request = new MockHttpServletRequest();
            request.addHeader("Authorization", bearerToken);

            Claims claims = JWTValidate.JWTValid(request, testSecret);
            assertEquals("socio@gymwise.com", claims.getSubject());
            assertEquals("Carlos Socio", claims.get("name"));
            assertEquals(42, ((Number) claims.get("userId")).intValue());
            assertNotNull(claims.get("authorities"));
        } finally {
            SecurityContextHolder.clearContext();
        }
    }

}
