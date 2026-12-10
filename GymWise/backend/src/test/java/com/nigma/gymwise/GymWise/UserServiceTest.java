package com.nigma.gymwise.GymWise;

import com.nigma.gymwise.GymWise.application.UploadFile;
import com.nigma.gymwise.GymWise.application.UserService;
import com.nigma.gymwise.GymWise.domain.model.UserProfile;
import com.nigma.gymwise.GymWise.domain.port.IUserRepository;
import com.nigma.gymwise.GymWise.infrastructure.adapter.IIaRecommendationCrudRepository;
import com.nigma.gymwise.GymWise.infrastructure.adapter.IUserCrudRepository;
import com.nigma.gymwise.GymWise.infrastructure.adapter.IUserMeasuresCrudRepository;
import com.nigma.gymwise.GymWise.infrastructure.adapter.IUserPreferencesCrudRepository;
import com.nigma.gymwise.GymWise.infrastructure.entity.UserPreferencesEntity;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;

import java.io.IOException;
import java.time.LocalDate;
import java.util.Collections;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class UserServiceTest {

    @Mock
    private IUserRepository iUserRepository;
    @Mock
    private IUserCrudRepository iUserCrudRepository;
    @Mock
    private JavaMailSender javaMailSender;
    @Mock
    private UploadFile uploadFile;
    @Mock
    private IUserMeasuresCrudRepository userMeasuresCrudRepository;
    @Mock
    private IUserPreferencesCrudRepository userPreferencesCrudRepository;
    @Mock
    private IIaRecommendationCrudRepository iaRecommendationCrudRepository;

    private UserService userService;

    @BeforeEach
    void setUp() {
        SecurityContextHolder.clearContext();
        userService = new UserService(
                iUserRepository,
                iUserCrudRepository,
                javaMailSender,
                new BCryptPasswordEncoder(),
                uploadFile,
                userMeasuresCrudRepository,
                userPreferencesCrudRepository,
                iaRecommendationCrudRepository
        );
    }

    @AfterEach
    void tearDown() {
        SecurityContextHolder.clearContext();
    }

    @Test
    @DisplayName("Seguridad: Impide escalamiento de privilegios forzando idRol=3 cuando un usuario no autenticado intenta registrarse como Admin (idRol=1)")
    void shouldForceClientRoleWhenUnauthenticatedUserAttemptsPrivilegeEscalation() throws IOException {
        UserProfile maliciousAttempt = new UserProfile();
        maliciousAttempt.setIdDocumentType(1);
        maliciousAttempt.setNDocument("1098765432");
        maliciousAttempt.setNameUser("Intruso");
        maliciousAttempt.setLastName("Test");
        maliciousAttempt.setBirthdate(LocalDate.of(1998, 5, 15));
        maliciousAttempt.setEmail("intruso@test.com");
        maliciousAttempt.setPhoneNumber("3001234567");
        maliciousAttempt.setPasswordUser("ClaveSegura123");
        maliciousAttempt.setIdRol(1); // Intento de inyectar rol Administrador
        maliciousAttempt.setGender("Masculino");

        when(iUserRepository.findByNDocument("1098765432")).thenReturn(Collections.emptyList());
        when(iUserRepository.findByEmail("intruso@test.com")).thenReturn(Collections.emptyList());
        when(iUserRepository.findByPhoneNumber("3001234567")).thenReturn(Collections.emptyList());
        when(iUserRepository.save(any(UserProfile.class))).thenAnswer(inv -> inv.getArgument(0));

        UserProfile saved = userService.save(maliciousAttempt, null);

        assertEquals(3, saved.getIdRol(), "El rol debe forzarse a 3 (Socio/Cliente)");
        assertNotEquals("ClaveSegura123", saved.getPasswordUser(), "La contraseña debe almacenarse con hash BCrypt");
        assertTrue(saved.getPasswordUser().startsWith("$2a$"));
    }

    @Test
    @DisplayName("Validación de negocio: Rechaza registro de menores de 13 años")
    void shouldRejectUserUnder13YearsOld() {
        UserProfile child = new UserProfile();
        child.setBirthdate(LocalDate.now().minusYears(10));

        IllegalArgumentException ex = assertThrows(IllegalArgumentException.class,
                () -> userService.save(child, null));

        assertTrue(ex.getMessage().contains("al menos 13 años"));
    }

    @Test
    @DisplayName("Motor heurístico de contingencia IA: Adapta ejercicios biomecánicos cuando el socio reporta lesión de rodilla y lumbar")
    void shouldGenerateBiomechanicalSafeFallbackPlanForKneeAndLumbarInjuries() {
        UserProfile user = new UserProfile();
        user.setNameUser("Laura");
        user.setBirthdate(LocalDate.of(1995, 3, 10));

        UserPreferencesEntity prefs = new UserPreferencesEntity();
        prefs.setGoal("Hipertrofia y recomposición");
        prefs.setLimitations("Lesión de menisco en rodilla derecha y hernia lumbar");

        UserService.WorkoutPlan plan = userService.generarPlanFallback(user, prefs, List.of());

        assertNotNull(plan);
        assertNotNull(plan.getPlan());
        assertEquals(4, plan.getPlan().getSemanas().size(), "Debe generar periodización de 4 semanas");

        String fullMessage = userService.construirMensaje(plan);
        assertTrue(fullMessage.contains("Prensa a 45° con rango controlado"), "Debe sustituir sentadilla libre por prensa controlada ante lesión de rodilla");
        assertTrue(fullMessage.contains("Remo en polea baja con soporte en pecho"), "Debe proteger zona lumbar en tracción");
    }

    @Test
    @DisplayName("Envío de correo apagado: Guarda la rutina generada en BD y omite el envío SMTP")
    void shouldNotSendEmailWhenRoutineEmailIsDisabled() {
        UserProfile user = new UserProfile();
        user.setIdUser(7);
        user.setNameUser("Carlos");
        user.setEmail("carlos@test.com");
        user.setBirthdate(LocalDate.of(1992, 6, 15));

        when(iUserRepository.findByEmail("carlos@test.com")).thenReturn(List.of(user));
        when(userPreferencesCrudRepository.findByIdUser(7)).thenReturn(java.util.Optional.empty());
        when(userMeasuresCrudRepository.findMeasuresHistoryByUserId(7)).thenReturn(List.of());

        UserService.WorkoutPlan plan = userService.generarYEnviarPlanParaUsuario("carlos@test.com");

        assertNotNull(plan);
        verify(iaRecommendationCrudRepository).save(any());
        verifyNoInteractions(javaMailSender);
    }
}

