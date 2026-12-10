package com.nigma.gymwise.GymWise;

import com.nigma.gymwise.GymWise.application.DashboardService;
import com.nigma.gymwise.GymWise.application.DietMealService;
import com.nigma.gymwise.GymWise.application.DietPlanService;
import com.nigma.gymwise.GymWise.application.FeedbackService;
import com.nigma.gymwise.GymWise.application.GymClassManagementService;
import com.nigma.gymwise.GymWise.application.MachineMaintenanceService;
import com.nigma.gymwise.GymWise.application.RegistrationService;
import com.nigma.gymwise.GymWise.application.UploadFile;
import com.nigma.gymwise.GymWise.application.UserMeasuresService;
import com.nigma.gymwise.GymWise.application.UserService;
import com.nigma.gymwise.GymWise.application.VipSessionService;
import com.nigma.gymwise.GymWise.application.payment.PaymentOrchestrationService;
import com.nigma.gymwise.GymWise.domain.model.DietMeal;
import com.nigma.gymwise.GymWise.domain.model.DietPlan;
import com.nigma.gymwise.GymWise.domain.model.ExerciseMachine;
import com.nigma.gymwise.GymWise.domain.model.Feedback;
import com.nigma.gymwise.GymWise.domain.model.UserMeasuresBody;
import com.nigma.gymwise.GymWise.domain.model.UserProfile;
import com.nigma.gymwise.GymWise.domain.port.IDietMealRepository;
import com.nigma.gymwise.GymWise.domain.port.IDietPlanRepository;
import com.nigma.gymwise.GymWise.domain.port.IExerciseMachineRepository;
import com.nigma.gymwise.GymWise.domain.port.IFeedbackRepository;
import com.nigma.gymwise.GymWise.domain.port.IUserMeasuresRepository;
import com.nigma.gymwise.GymWise.domain.port.IUserRepository;
import com.nigma.gymwise.GymWise.infrastructure.adapter.*;
import com.nigma.gymwise.GymWise.infrastructure.dto.report.CreateVipSessionDTO;
import com.nigma.gymwise.GymWise.infrastructure.entity.ClassScheduleEntity;
import com.nigma.gymwise.GymWise.infrastructure.entity.MachineMaintenanceEntity;
import com.nigma.gymwise.GymWise.infrastructure.entity.UserMembershipEntity;
import com.nigma.gymwise.GymWise.infrastructure.entity.UserProfileEntity;
import com.nigma.gymwise.GymWise.infrastructure.entity.VipTrainingSessionEntity;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.ZoneId;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class BusinessValidationTests {

    private static final ZoneId COLOMBIA_ZONE = ZoneId.of("America/Bogota");

    @Mock private IGymClassCrudRepository gymClassRepo;
    @Mock private IClassScheduleCrudRepository scheduleRepo;
    @Mock private IClassEnrollmentCrudRepository enrollmentRepo;
    @Mock private IUserCrudRepository userCrudRepo;
    @Mock private IVipTrainingSessionCrudRepository vipSessionRepo;
    @Mock private UploadFile uploadFile;

    @Mock private IUserMembershipCrudRepository membershipRepo;
    @Mock private IMembershipTypeCrudRepository membershipTypeRepo;
    @Mock private IPaymentCrudRepository paymentRepo;
    @Mock private IUserRecordCrudRepository userRecordRepo;
    @Mock private IMachineMaintenanceCrudRepository maintenanceRepo;
    @Mock private IIaRecommendationCrudRepository iaRecommendationRepo;
    @Mock private IUserMeasuresCrudRepository userMeasuresRepo;
    @Mock private IUserPreferencesCrudRepository userPreferencesRepo;
    @Mock private INotificationCrudRepository notificationRepo;
    @Mock private UserService userService;
    @Mock private PaymentOrchestrationService paymentOrchestrationService;

    @Mock private IUserRepository userRepository;
    @Mock private BCryptPasswordEncoder passwordEncoder;
    @Mock private IExerciseMachineRepository machineRepository;
    @Mock private IFeedbackRepository feedbackRepository;
    @Mock private IDietPlanRepository dietPlanRepository;
    @Mock private IDietMealRepository dietMealRepository;
    @Mock private IUserMeasuresRepository measuresRepository;

    private UserProfileEntity trainerEntity(Integer id) {
        UserProfileEntity u = new UserProfileEntity();
        u.setIdUser(id);
        u.setIdRol(2);
        u.setNameUser("Diego");
        u.setLastName("Ramírez");
        return u;
    }

    @Test
    @DisplayName("Clases: Rechaza programar dos clases cruzadas para el mismo instructor a la misma hora")
    void shouldRejectOverlappingInstructorGroupClass() {
        GymClassManagementService service = new GymClassManagementService(
                gymClassRepo, scheduleRepo, enrollmentRepo, userCrudRepo, vipSessionRepo, membershipRepo, uploadFile);

        LocalDateTime start = LocalDate.now(COLOMBIA_ZONE).plusDays(2).atTime(8, 0);
        LocalDateTime end = start.plusHours(1);

        ClassScheduleEntity existing = new ClassScheduleEntity(10, 1, 5, start, end, "Sala Box", 20);
        ClassScheduleEntity incoming = new ClassScheduleEntity(null, 2, 5, start, end, "Zona Principal", 20);

        when(gymClassRepo.existsById(2)).thenReturn(true);
        when(userCrudRepo.findById(5)).thenReturn(Optional.of(trainerEntity(5)));
        when(scheduleRepo.findOverlappingInstructorSchedules(5, start, end, null)).thenReturn(List.of(existing));

        IllegalArgumentException ex = assertThrows(IllegalArgumentException.class, () -> service.saveSchedule(incoming));
        assertTrue(ex.getMessage().contains("ya tiene otra clase programada"));
        verify(scheduleRepo, never()).save(any());
    }

    @Test
    @DisplayName("Clases: Rechaza programar clase en una sala ya ocupada en el mismo horario")
    void shouldRejectOverlappingRoomGroupClass() {
        GymClassManagementService service = new GymClassManagementService(
                gymClassRepo, scheduleRepo, enrollmentRepo, userCrudRepo, vipSessionRepo, membershipRepo, uploadFile);

        LocalDateTime start = LocalDate.now(COLOMBIA_ZONE).plusDays(2).atTime(9, 0);
        LocalDateTime end = start.plusHours(1);

        ClassScheduleEntity roomConflict = new ClassScheduleEntity(11, 1, 6, start, end, "Zona Principal", 20);
        ClassScheduleEntity incoming = new ClassScheduleEntity(null, 2, 5, start, end, "Zona Principal", 20);

        when(gymClassRepo.existsById(2)).thenReturn(true);
        when(userCrudRepo.findById(5)).thenReturn(Optional.of(trainerEntity(5)));
        when(scheduleRepo.findOverlappingInstructorSchedules(5, start, end, null)).thenReturn(List.of());
        when(vipSessionRepo.findByTrainerIdAndSessionDateOrderByStartTimeAsc(5, start.toLocalDate())).thenReturn(List.of());
        when(scheduleRepo.findOverlappingRoomSchedules("Zona Principal", start, end, null)).thenReturn(List.of(roomConflict));

        IllegalArgumentException ex = assertThrows(IllegalArgumentException.class, () -> service.saveSchedule(incoming));
        assertTrue(ex.getMessage().contains("La sala 'Zona Principal' ya está reservada"));
        verify(scheduleRepo, never()).save(any());
    }

    @Test
    @DisplayName("Cruce VIP vs Clase: Rechaza clase grupal si el instructor tiene sesión VIP agendada en ese horario")
    void shouldRejectGroupClassWhenInstructorHasVipSession() {
        GymClassManagementService service = new GymClassManagementService(
                gymClassRepo, scheduleRepo, enrollmentRepo, userCrudRepo, vipSessionRepo, membershipRepo, uploadFile);

        LocalDate targetDate = LocalDate.now(COLOMBIA_ZONE).plusDays(2);
        LocalDateTime start = targetDate.atTime(10, 0);
        LocalDateTime end = start.plusHours(1);

        VipTrainingSessionEntity vip = VipTrainingSessionEntity.builder()
                .id(77)
                .userId(99)
                .trainerId(5)
                .sessionDate(targetDate)
                .startTime(LocalTime.of(10, 0))
                .endTime(LocalTime.of(11, 0))
                .status("SCHEDULED")
                .build();

        ClassScheduleEntity incoming = new ClassScheduleEntity(null, 2, 5, start, end, "Zona Principal", 20);

        when(gymClassRepo.existsById(2)).thenReturn(true);
        when(userCrudRepo.findById(5)).thenReturn(Optional.of(trainerEntity(5)));
        when(scheduleRepo.findOverlappingInstructorSchedules(5, start, end, null)).thenReturn(List.of());
        when(vipSessionRepo.findByTrainerIdAndSessionDateOrderByStartTimeAsc(5, targetDate)).thenReturn(List.of(vip));

        IllegalArgumentException ex = assertThrows(IllegalArgumentException.class, () -> service.saveSchedule(incoming));
        assertTrue(ex.getMessage().contains("sesión VIP 1-a-1 agendada"));
    }

    @Test
    @DisplayName("Cruce VIP vs Clase: Rechaza sesión VIP si el entrenador ya tiene clase grupal a esa hora")
    void shouldRejectVipSessionWhenTrainerHasGroupClass() {
        VipSessionService vipService = new VipSessionService(
                vipSessionRepo, scheduleRepo, membershipRepo, userCrudRepo, membershipTypeRepo);

        LocalDate date = LocalDate.now(COLOMBIA_ZONE).plusDays(2);
        LocalTime startTime = LocalTime.of(14, 0);

        UserProfileEntity client = new UserProfileEntity();
        client.setIdUser(15);
        client.setIdRol(3);
        UserMembershipEntity mbs = new UserMembershipEntity();
        mbs.setUserId(15);
        mbs.setTypeMembershipId(3);

        ClassScheduleEntity groupClass = new ClassScheduleEntity(
                20, 1, 5, date.atTime(14, 0), date.atTime(15, 0), "Zona Principal", 20);

        CreateVipSessionDTO dto = new CreateVipSessionDTO();
        dto.setUserId(15);
        dto.setTrainerId(5);
        dto.setSessionDate(date);
        dto.setStartTime(startTime);

        when(membershipRepo.findByUserId(15)).thenReturn(Optional.of(mbs));
        when(vipSessionRepo.findOverlappingTrainerSessions(5, date, startTime, startTime.plusHours(1), null)).thenReturn(List.of());
        when(vipSessionRepo.findOverlappingClientSessions(15, date, startTime, startTime.plusHours(1), null)).thenReturn(List.of());
        when(scheduleRepo.findSchedulesByInstructorBetween(5, date.atTime(14, 0), date.atTime(15, 0)))
                .thenReturn(List.of(groupClass));

        IllegalArgumentException ex = assertThrows(IllegalArgumentException.class, () -> vipService.createSession(dto));
        assertTrue(ex.getMessage().contains("clase grupal programada"));
    }

    @Test
    @DisplayName("Inscripción: Rechaza inscribir a un socio en dos clases que se cruzan en horario")
    void shouldRejectStudentOverlappingClassEnrollment() {
        GymClassManagementService service = new GymClassManagementService(
                gymClassRepo, scheduleRepo, enrollmentRepo, userCrudRepo, vipSessionRepo, membershipRepo, uploadFile);

        LocalDateTime start = LocalDate.now(COLOMBIA_ZONE).plusDays(2).atTime(18, 0);
        LocalDateTime end = start.plusHours(1);
        ClassScheduleEntity targetSchedule = new ClassScheduleEntity(50, 1, 5, start, end, "Sala Box", 20);
        ClassScheduleEntity alreadyEnrolled = new ClassScheduleEntity(51, 2, 6, start, end, "Sala Zen", 20);

        when(scheduleRepo.findById(50)).thenReturn(Optional.of(targetSchedule));
        when(userCrudRepo.existsById(15)).thenReturn(true);
        when(enrollmentRepo.existsByScheduleIdAndUserId(50, 15)).thenReturn(false);
        when(scheduleRepo.findOverlappingStudentSchedules(15, start, end)).thenReturn(List.of(alreadyEnrolled));

        IllegalStateException ex = assertThrows(IllegalStateException.class, () -> service.enrollUser(50, 15));
        assertTrue(ex.getMessage().contains("otra clase grupal que se cruza"));
    }

    @Test
    @DisplayName("Registro público: Rechaza correo duplicado y edad menor a 13 años")
    void shouldRejectDuplicateEmailAndUnderageOnPublicRegistration() {
        RegistrationService regService = new RegistrationService(userRepository, passwordEncoder, uploadFile);

        UserProfile underage = new UserProfile(null, 1, "1020304050", "Ana", "Gómez",
                LocalDate.now(COLOMBIA_ZONE).minusYears(10), "ana@gymwise.com", "3001234567", "secret123", 3, null, "F");
        assertThrows(IllegalArgumentException.class, () -> regService.register(underage, null));

        UserProfile dupEmail = new UserProfile(null, 1, "1020304050", "Ana", "Gómez",
                LocalDate.of(1998, 5, 10), "ana@gymwise.com", "3001234567", "secret123", 3, null, "F");
        when(userRepository.findByNDocument("1020304050")).thenReturn(List.of());
        when(userRepository.findByEmail("ana@gymwise.com")).thenReturn(List.of(dupEmail));

        IllegalArgumentException ex = assertThrows(IllegalArgumentException.class, () -> regService.register(dupEmail, null));
        assertTrue(ex.getMessage().contains("correo electrónico ya se encuentra registrado"));
    }

    @Test
    @DisplayName("Mantenimiento: Rechaza alerta si la máquina no existe o la prioridad es inválida")
    void shouldValidateMaintenanceMachineAndPriority() {
        MachineMaintenanceService maintService = new MachineMaintenanceService(maintenanceRepo, machineRepository);

        MachineMaintenanceEntity missingMachine = new MachineMaintenanceEntity();
        missingMachine.setMachineId(999);
        missingMachine.setIssueDescription("Ruido fuerte en polea");
        when(machineRepository.findById(999)).thenReturn(Optional.empty());
        assertThrows(IllegalArgumentException.class, () -> maintService.createAlert(missingMachine));

        MachineMaintenanceEntity invalidPrio = new MachineMaintenanceEntity();
        invalidPrio.setMachineId(1);
        invalidPrio.setIssueDescription("Cable desgastado");
        invalidPrio.setPriority("URGENTE_INVALIDA");
        when(machineRepository.findById(1)).thenReturn(Optional.of(new ExerciseMachine()));
        assertThrows(IllegalArgumentException.class, () -> maintService.createAlert(invalidPrio));
    }

    @Test
    @DisplayName("Acceso QR / Check-in: Bloquea ingreso cuando la membresía del socio está vencida")
    void shouldBlockCheckInForExpiredMembership() {
        DashboardService dashboardService = new DashboardService(
                membershipRepo, paymentRepo, userCrudRepo, userRecordRepo, enrollmentRepo,
                maintenanceRepo, scheduleRepo, vipSessionRepo, membershipTypeRepo,
                iaRecommendationRepo, userMeasuresRepo, userPreferencesRepo,
                notificationRepo, userService, paymentOrchestrationService);

        UserProfileEntity member = new UserProfileEntity();
        member.setIdUser(44);
        member.setNameUser("Carlos");
        member.setLastName("Pérez");
        member.setNDocument("1020456789");

        UserMembershipEntity expiredMbs = new UserMembershipEntity();
        expiredMbs.setUserId(44);
        expiredMbs.setTypeMembershipId(1);
        expiredMbs.setActive(true);
        expiredMbs.setExpirationDate(LocalDate.now(COLOMBIA_ZONE).minusDays(2));

        when(userCrudRepo.findByNDocument("1020456789")).thenReturn(List.of(member));
        when(membershipRepo.findByUserId(44)).thenReturn(Optional.of(expiredMbs));

        IllegalStateException ex = assertThrows(IllegalStateException.class,
                () -> dashboardService.registerCheckIn("1020456789", "admin@gymwise.com"));
        assertTrue(ex.getMessage().contains("VENCIDA"));
        verify(userRecordRepo, never()).save(any());
    }

    @Test
    @DisplayName("Inscripción a Clases: Bloquea inscripción cuando la membresía del socio está vencida o inactiva")
    void shouldRejectClassEnrollmentForExpiredMembership() {
        GymClassManagementService service = new GymClassManagementService(
                gymClassRepo, scheduleRepo, enrollmentRepo, userCrudRepo, vipSessionRepo, membershipRepo, uploadFile);

        LocalDateTime start = LocalDate.now(COLOMBIA_ZONE).plusDays(2).atTime(18, 0);
        LocalDateTime end = start.plusHours(1);
        ClassScheduleEntity targetSchedule = new ClassScheduleEntity(50, 1, 5, start, end, "Sala Box", 20);

        UserMembershipEntity expiredMbs = new UserMembershipEntity();
        expiredMbs.setUserId(15);
        expiredMbs.setActive(true);
        expiredMbs.setExpirationDate(LocalDate.now(COLOMBIA_ZONE).minusDays(1));

        when(scheduleRepo.findById(50)).thenReturn(Optional.of(targetSchedule));
        when(userCrudRepo.existsById(15)).thenReturn(true);
        when(membershipRepo.findByUserId(15)).thenReturn(Optional.of(expiredMbs));

        IllegalStateException ex = assertThrows(IllegalStateException.class, () -> service.enrollUser(50, 15));
        assertTrue(ex.getMessage().contains("VENCIDA"));
        verify(enrollmentRepo, never()).save(any());
    }

    @Test
    @DisplayName("Validación secundaria: Rechaza rating inválido, calorías negativas y medidas negativas")
    void shouldValidateFeedbackDietAndMeasuresServices() {
        FeedbackService feedbackService = new FeedbackService(feedbackRepository);
        Feedback invalidRating = new Feedback(null, 1, 6, "Buena atención", null);
        assertThrows(IllegalArgumentException.class, () -> feedbackService.save(invalidRating));

        DietPlanService dietPlanService = new DietPlanService(dietPlanRepository);
        DietPlan invalidCalories = new DietPlan(null, 1, 0, 100, 50, null);
        assertThrows(IllegalArgumentException.class, () -> dietPlanService.save(invalidCalories));

        UserMeasuresService measuresService = new UserMeasuresService(measuresRepository);
        UserMeasuresBody invalidWeight = new UserMeasuresBody();
        invalidWeight.setIdUser(1);
        invalidWeight.setWeight(new BigDecimal("-5"));
        assertThrows(IllegalArgumentException.class, () -> measuresService.save(invalidWeight));

        DietMealService dietMealService = new DietMealService();
        DietMeal missingName = new DietMeal(null, 1, "Almuerzo", "   ", 500, 40, 50, 15);
        assertThrows(IllegalArgumentException.class, () -> dietMealService.create(missingName));
    }
}
