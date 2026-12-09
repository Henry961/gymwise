package com.nigma.gymwise.GymWise;

import com.nigma.gymwise.GymWise.application.VipSessionService;
import com.nigma.gymwise.GymWise.infrastructure.adapter.IMembershipTypeCrudRepository;
import com.nigma.gymwise.GymWise.infrastructure.adapter.IUserCrudRepository;
import com.nigma.gymwise.GymWise.infrastructure.adapter.IUserMembershipCrudRepository;
import com.nigma.gymwise.GymWise.infrastructure.adapter.IVipTrainingSessionCrudRepository;
import com.nigma.gymwise.GymWise.infrastructure.dto.report.CreateVipSessionDTO;
import com.nigma.gymwise.GymWise.infrastructure.dto.report.VipSessionDetailDTO;
import com.nigma.gymwise.GymWise.infrastructure.entity.UserMembershipEntity;
import com.nigma.gymwise.GymWise.infrastructure.entity.UserProfileEntity;
import com.nigma.gymwise.GymWise.infrastructure.entity.VipTrainingSessionEntity;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.LocalDate;
import java.time.LocalTime;
import java.util.Collections;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class VipSessionServiceTest {

    @Mock
    private IVipTrainingSessionCrudRepository vipSessionRepo;
    @Mock
    private IUserMembershipCrudRepository membershipRepo;
    @Mock
    private IUserCrudRepository userRepo;
    @Mock
    private IMembershipTypeCrudRepository membershipTypeRepo;

    @InjectMocks
    private VipSessionService vipSessionService;

    @Test
    @DisplayName("Regla de negocio: Rechaza agendar sesión 1-a-1 si el socio tiene Membresía General (tipo 1)")
    void shouldRejectVipSessionForGeneralMembershipClient() {
        UserMembershipEntity generalMbs = new UserMembershipEntity();
        generalMbs.setUserId(15);
        generalMbs.setTypeMembershipId(1); // Membresía General

        when(membershipRepo.findByUserId(15)).thenReturn(Optional.of(generalMbs));

        CreateVipSessionDTO dto = new CreateVipSessionDTO(
                15, 2, LocalDate.now().plusDays(1), LocalTime.of(9, 0),
                "Entrenamiento fuerza", false, null
        );

        IllegalArgumentException ex = assertThrows(IllegalArgumentException.class,
                () -> vipSessionService.createSession(dto));

        assertTrue(ex.getMessage().contains("Membresía General"));
        verify(vipSessionRepo, never()).save(any());
    }

    @Test
    @DisplayName("Validación de solapamiento: Rechaza agendar sesión cuando el entrenador ya tiene cruce de horario")
    void shouldRejectWhenTrainerHasOverlappingSession() {
        UserMembershipEntity vipMbs = new UserMembershipEntity();
        vipMbs.setUserId(15);
        vipMbs.setTypeMembershipId(3); // VIP

        LocalDate date = LocalDate.now().plusDays(2);
        LocalTime start = LocalTime.of(10, 0);
        LocalTime end = LocalTime.of(11, 0);

        VipTrainingSessionEntity existingConflict = VipTrainingSessionEntity.builder()
                .id(100)
                .trainerId(2)
                .userId(20)
                .sessionDate(date)
                .startTime(start)
                .endTime(end)
                .status("SCHEDULED")
                .build();

        when(membershipRepo.findByUserId(15)).thenReturn(Optional.of(vipMbs));
        when(vipSessionRepo.findOverlappingTrainerSessions(2, date, start, end, null))
                .thenReturn(List.of(existingConflict));

        CreateVipSessionDTO dto = new CreateVipSessionDTO(
                15, 2, date, start, "Sesión hipertrofia", false, null
        );

        IllegalArgumentException ex = assertThrows(IllegalArgumentException.class,
                () -> vipSessionService.createSession(dto));

        assertTrue(ex.getMessage().contains("se cruza con este horario"));
        verify(vipSessionRepo, never()).save(any());
    }

    @Test
    @DisplayName("Agendamiento exitoso: Crea sesión de 1 hora exacta y asigna al entrenador dedicado")
    void shouldCreateSingleVipSessionAndAssignTrainer() {
        UserMembershipEntity vipMbs = new UserMembershipEntity();
        vipMbs.setId(5);
        vipMbs.setUserId(15);
        vipMbs.setTypeMembershipId(3);

        LocalDate date = LocalDate.now().plusDays(3);
        LocalTime start = LocalTime.of(14, 0);
        LocalTime end = LocalTime.of(15, 0);

        VipTrainingSessionEntity savedEntity = VipTrainingSessionEntity.builder()
                .id(201)
                .userId(15)
                .trainerId(2)
                .sessionDate(date)
                .startTime(start)
                .endTime(end)
                .status("SCHEDULED")
                .notes("Sesión VIP")
                .build();

        UserProfileEntity client = new UserProfileEntity();
        client.setIdUser(15);
        client.setNameUser("Carlos");
        client.setLastName("Pérez");

        UserProfileEntity trainer = new UserProfileEntity();
        trainer.setIdUser(2);
        trainer.setNameUser("Andrés");
        trainer.setLastName("Coach");

        when(membershipRepo.findByUserId(15)).thenReturn(Optional.of(vipMbs));
        when(vipSessionRepo.findOverlappingTrainerSessions(2, date, start, end, null)).thenReturn(Collections.emptyList());
        when(vipSessionRepo.findOverlappingClientSessions(15, date, start, end, null)).thenReturn(Collections.emptyList());
        when(vipSessionRepo.save(any(VipTrainingSessionEntity.class))).thenReturn(savedEntity);
        when(vipSessionRepo.findById(201)).thenReturn(Optional.of(savedEntity));
        when(userRepo.findAllById(any())).thenReturn(List.of(client, trainer));
        when(membershipTypeRepo.findAll()).thenReturn(Collections.emptyList());

        CreateVipSessionDTO dto = new CreateVipSessionDTO(
                15, 2, date, start, "Sesión VIP", false, null
        );

        VipSessionDetailDTO result = vipSessionService.createSession(dto);

        assertNotNull(result);
        assertEquals(201, result.getSessionId());
        assertEquals(start, result.getStartTime());
        assertEquals(end, result.getEndTime());
        assertEquals(60, result.getDurationMinutes());
        assertEquals(2, vipMbs.getTrainerId(), "Debe asignar automáticamente el entrenador al socio VIP");
        verify(userRepo, never()).findAll(); // Confirma que ya no hace full-table scan
    }
}

