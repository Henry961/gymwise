package com.nigma.gymwise.GymWise.application;

import com.nigma.gymwise.GymWise.infrastructure.adapter.IClassScheduleCrudRepository;
import com.nigma.gymwise.GymWise.infrastructure.adapter.IMembershipTypeCrudRepository;
import com.nigma.gymwise.GymWise.infrastructure.adapter.IUserCrudRepository;
import com.nigma.gymwise.GymWise.infrastructure.adapter.IUserMembershipCrudRepository;
import com.nigma.gymwise.GymWise.infrastructure.adapter.IVipTrainingSessionCrudRepository;
import com.nigma.gymwise.GymWise.infrastructure.dto.report.AssignTrainerDTO;
import com.nigma.gymwise.GymWise.infrastructure.dto.report.CreateVipSessionDTO;
import com.nigma.gymwise.GymWise.infrastructure.dto.report.UpdateVipSessionDTO;
import com.nigma.gymwise.GymWise.infrastructure.dto.report.VipClientDetailDTO;
import com.nigma.gymwise.GymWise.infrastructure.dto.report.VipSessionDetailDTO;
import com.nigma.gymwise.GymWise.infrastructure.entity.ClassScheduleEntity;
import com.nigma.gymwise.GymWise.infrastructure.entity.MembershipTypeEntity;
import com.nigma.gymwise.GymWise.infrastructure.entity.UserMembershipEntity;
import com.nigma.gymwise.GymWise.infrastructure.entity.UserProfileEntity;
import com.nigma.gymwise.GymWise.infrastructure.entity.VipTrainingSessionEntity;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.ZoneId;
import java.util.*;
import java.util.function.Function;
import java.util.stream.Collectors;
import java.util.stream.StreamSupport;

@Slf4j
@Service
@RequiredArgsConstructor
public class VipSessionService {

    private static final ZoneId COLOMBIA_ZONE = ZoneId.of("America/Bogota");

    private final IVipTrainingSessionCrudRepository vipSessionRepo;
    private final IClassScheduleCrudRepository scheduleRepo;
    private final IUserMembershipCrudRepository membershipRepo;
    private final IUserCrudRepository userRepo;
    private final IMembershipTypeCrudRepository membershipTypeRepo;

    /**
     * Retrieve all VIP training sessions filtered by date range, trainer, client, and status.
     */
    @Transactional(readOnly = true)
    public List<VipSessionDetailDTO> getSessions(LocalDate startDate, LocalDate endDate, Integer trainerId, Integer userId, String status) {
        LocalDate start = startDate != null ? startDate : LocalDate.now().minusMonths(1);
        LocalDate end = endDate != null ? endDate : LocalDate.now().plusMonths(2);

        List<VipTrainingSessionEntity> filteredSessions = vipSessionRepo
                .findBySessionDateBetweenOrderBySessionDateDescStartTimeAsc(start, end)
                .stream()
                .filter(s -> trainerId == null || s.getTrainerId().equals(trainerId))
                .filter(s -> userId == null || s.getUserId().equals(userId))
                .filter(s -> status == null || status.trim().isEmpty() || s.getStatus().equalsIgnoreCase(status.trim()))
                .collect(Collectors.toList());

        if (filteredSessions.isEmpty()) {
            return Collections.emptyList();
        }

        Set<Integer> participantIds = new HashSet<>();
        for (VipTrainingSessionEntity s : filteredSessions) {
            if (s.getUserId() != null) participantIds.add(s.getUserId());
            if (s.getTrainerId() != null) participantIds.add(s.getTrainerId());
        }

        Map<Integer, UserProfileEntity> userMap = StreamSupport.stream(userRepo.findAllById(participantIds).spliterator(), false)
                .collect(Collectors.toMap(UserProfileEntity::getIdUser, Function.identity(), (a, b) -> a));

        Map<Integer, String> membershipTypeMap = StreamSupport.stream(membershipTypeRepo.findAll().spliterator(), false)
                .collect(Collectors.toMap(MembershipTypeEntity::getId, MembershipTypeEntity::getNameMembership, (a, b) -> a));

        Map<Integer, UserMembershipEntity> clientMembershipMap = membershipRepo.findByTypeMembershipIdIn(Arrays.asList(2, 3))
                .stream()
                .filter(m -> m.getUserId() != null)
                .collect(Collectors.toMap(UserMembershipEntity::getUserId, Function.identity(), (a, b) -> a));

        return filteredSessions.stream()
                .map(s -> mapToDetailDTO(s, userMap, clientMembershipMap, membershipTypeMap))
                .collect(Collectors.toList());
    }

    /**
     * Get a specific session by its primary key ID.
     */
    @Transactional(readOnly = true)
    public VipSessionDetailDTO getSessionById(Integer id) {
        VipTrainingSessionEntity session = vipSessionRepo.findById(id)
                .orElseThrow(() -> new NoSuchElementException("Sesión VIP con ID #" + id + " no encontrada."));

        Set<Integer> participantIds = new HashSet<>();
        if (session.getUserId() != null) participantIds.add(session.getUserId());
        if (session.getTrainerId() != null) participantIds.add(session.getTrainerId());

        Map<Integer, UserProfileEntity> userMap = StreamSupport.stream(userRepo.findAllById(participantIds).spliterator(), false)
                .collect(Collectors.toMap(UserProfileEntity::getIdUser, Function.identity(), (a, b) -> a));

        Map<Integer, String> membershipTypeMap = StreamSupport.stream(membershipTypeRepo.findAll().spliterator(), false)
                .collect(Collectors.toMap(MembershipTypeEntity::getId, MembershipTypeEntity::getNameMembership, (a, b) -> a));

        Map<Integer, UserMembershipEntity> clientMembershipMap = new HashMap<>();
        if (session.getUserId() != null) {
            membershipRepo.findByUserId(session.getUserId())
                    .ifPresent(mbs -> clientMembershipMap.put(session.getUserId(), mbs));
        }

        return mapToDetailDTO(session, userMap, clientMembershipMap, membershipTypeMap);
    }

    /**
     * Create a new 1-hour VIP session with schedule overlap validation.
     * Supports recurring sessions for selected days of week up to client's membership expiration (or 12 weeks).
     */
    @Transactional
    public VipSessionDetailDTO createSession(CreateVipSessionDTO dto) {
        if (dto.getUserId() == null || dto.getTrainerId() == null || dto.getSessionDate() == null || dto.getStartTime() == null) {
            throw new IllegalArgumentException("Todos los campos obligatorios deben proporcionarse (socio, entrenador, fecha y hora de inicio).");
        }
        validateParticipants(dto.getUserId(), dto.getTrainerId());

        if (dto.getSessionDate().isBefore(LocalDate.now(COLOMBIA_ZONE))) {
            throw new IllegalArgumentException("No puedes agendar una sesión personalizada en una fecha pasada (" + dto.getSessionDate() + ").");
        }

        // Validate client membership: General membership cannot have personal trainer or 1-on-1 sessions
        UserMembershipEntity clientMbs = membershipRepo.findByUserId(dto.getUserId())
                .orElseThrow(() -> new IllegalArgumentException("El cliente no cuenta con una membresía registrada."));

        if (clientMbs.getTypeMembershipId() != null && clientMbs.getTypeMembershipId() == 1) {
            throw new IllegalArgumentException("El socio tiene Membresía General. Las sesiones personalizadas 1-a-1 y entrenador asignado son exclusivos para planes Personalizado y VIP.");
        }

        LocalTime startTime = dto.getStartTime();
        LocalTime endTime = startTime.plusHours(1); // Enforce exactly 1 hour duration!
        String baseNotes = (dto.getNotes() != null && !dto.getNotes().trim().isEmpty())
                ? dto.getNotes().trim()
                : "Sesión Personalizada VIP (1 Hora)";

        boolean isRecurring = Boolean.TRUE.equals(dto.getIsRecurring());

        if (!isRecurring) {
            // Overlap checks for single session (VIP + Group Classes)
            List<VipTrainingSessionEntity> overlappingTrainer = vipSessionRepo.findOverlappingTrainerSessions(
                    dto.getTrainerId(), dto.getSessionDate(), startTime, endTime, null);
            if (!overlappingTrainer.isEmpty()) {
                throw new IllegalArgumentException("El entrenador seleccionado ya tiene una sesión agendada que se cruza con este horario (" + startTime + " - " + endTime + ").");
            }

            List<VipTrainingSessionEntity> overlappingClient = vipSessionRepo.findOverlappingClientSessions(
                    dto.getUserId(), dto.getSessionDate(), startTime, endTime, null);
            if (!overlappingClient.isEmpty()) {
                throw new IllegalArgumentException("El socio ya tiene una sesión agendada que se cruza con este horario (" + startTime + " - " + endTime + ").");
            }

            validateNoGroupClassConflict(dto.getUserId(), dto.getTrainerId(), dto.getSessionDate(), startTime, endTime);

            VipTrainingSessionEntity session = VipTrainingSessionEntity.builder()
                    .userId(dto.getUserId())
                    .trainerId(dto.getTrainerId())
                    .sessionDate(dto.getSessionDate())
                    .startTime(startTime)
                    .endTime(endTime)
                    .status("SCHEDULED")
                    .notes(baseNotes)
                    .createdAt(LocalDateTime.now())
                    .build();

            VipTrainingSessionEntity saved = vipSessionRepo.save(session);
            updateDedicatedTrainer(dto.getUserId(), dto.getTrainerId());

            return getSessionById(saved.getId());
        }

        // Recurring generation logic
        Set<DayOfWeek> targetDays = new HashSet<>();
        if (dto.getRepeatDays() != null && !dto.getRepeatDays().isEmpty()) {
            for (String dayStr : dto.getRepeatDays()) {
                try {
                    targetDays.add(parseDayOfWeek(dayStr));
                } catch (Exception ex) {
                    log.warn("Día no reconocido: {}", dayStr);
                }
            }
        }
        if (targetDays.isEmpty()) {
            targetDays.add(dto.getSessionDate().getDayOfWeek());
        }

        // Determine horizon end date based on membership expiration date or 12 weeks
        LocalDate maxHorizon = dto.getSessionDate().plusWeeks(52); // max 1 year safety horizon
        LocalDate horizonEnd = dto.getSessionDate().plusWeeks(12);  // default 12 weeks (3 months)

        if (clientMbs.getExpirationDate() != null) {
            LocalDate mbsExp = clientMbs.getExpirationDate();
            if (mbsExp.isAfter(dto.getSessionDate())) {
                horizonEnd = mbsExp.isAfter(maxHorizon) ? maxHorizon : mbsExp;
            }
        }

        String recurringGroupId = UUID.randomUUID().toString();
        List<VipTrainingSessionEntity> sessionsToSave = new ArrayList<>();
        LocalDate currentDate = dto.getSessionDate();

        while (!currentDate.isAfter(horizonEnd)) {
            if (targetDays.contains(currentDate.getDayOfWeek())) {
                List<VipTrainingSessionEntity> ovTrainer = vipSessionRepo.findOverlappingTrainerSessions(
                        dto.getTrainerId(), currentDate, startTime, endTime, null);
                List<VipTrainingSessionEntity> ovClient = vipSessionRepo.findOverlappingClientSessions(
                        dto.getUserId(), currentDate, startTime, endTime, null);
                boolean hasGroupClassConflict = hasAnyGroupClassConflict(dto.getUserId(), dto.getTrainerId(), currentDate, startTime, endTime);

                if (ovTrainer.isEmpty() && ovClient.isEmpty() && !hasGroupClassConflict) {
                    sessionsToSave.add(VipTrainingSessionEntity.builder()
                            .userId(dto.getUserId())
                            .trainerId(dto.getTrainerId())
                            .sessionDate(currentDate)
                            .startTime(startTime)
                            .endTime(endTime)
                            .status("SCHEDULED")
                            .notes(baseNotes)
                            .recurringGroupId(recurringGroupId)
                            .createdAt(LocalDateTime.now())
                            .build());
                } else if (currentDate.equals(dto.getSessionDate())) {
                    if (!ovTrainer.isEmpty()) {
                        throw new IllegalArgumentException("El entrenador ya tiene una sesión agendada que se cruza el " + currentDate + " a las " + startTime + ".");
                    } else if (!ovClient.isEmpty()) {
                        throw new IllegalArgumentException("El socio ya tiene una sesión agendada que se cruza el " + currentDate + " a las " + startTime + ".");
                    } else {
                        validateNoGroupClassConflict(dto.getUserId(), dto.getTrainerId(), currentDate, startTime, endTime);
                    }
                }
            }
            currentDate = currentDate.plusDays(1);
        }

        if (sessionsToSave.isEmpty()) {
            throw new IllegalArgumentException("No fue posible generar sesiones recurrentes debido a cruces de horario.");
        }

        List<VipTrainingSessionEntity> savedAll = vipSessionRepo.saveAll(sessionsToSave);
        updateDedicatedTrainer(dto.getUserId(), dto.getTrainerId());

        return getSessionById(savedAll.get(0).getId());
    }

    /**
     * Update an existing VIP session (modify date/time/trainer/client for Admin, or status/notes for Trainer).
     */
    @Transactional
    public VipSessionDetailDTO updateSession(Integer id, UpdateVipSessionDTO dto, Integer currentUserId, Integer currentRoleId) {
        VipTrainingSessionEntity session = vipSessionRepo.findById(id)
                .orElseThrow(() -> new NoSuchElementException("Sesión VIP #" + id + " no encontrada."));

        boolean isAdmin = currentRoleId != null && currentRoleId == 1;
        boolean isAssignedTrainer = currentRoleId != null && currentRoleId == 2 && session.getTrainerId().equals(currentUserId);

        if (!isAdmin && !isAssignedTrainer) {
            throw new SecurityException("No tienes autorización para modificar esta sesión.");
        }

        String normalizedStatus = dto.getStatus() != null && !dto.getStatus().trim().isEmpty()
                ? normalizeStatus(dto.getStatus())
                : null;

        // If trainer (role 2): can only update status (ATTENDED, ABSENT, CANCELLED) and notes
        if (!isAdmin) {
            if (normalizedStatus != null) {
                session.setStatus(normalizedStatus);
            }
            if (dto.getNotes() != null) {
                session.setNotes(dto.getNotes().trim());
            }
            vipSessionRepo.save(session);
            return getSessionById(id);
        }

        // If admin (role 1): can update all fields including date, time, and participant reassignments
        Integer targetUserId = dto.getUserId() != null ? dto.getUserId() : session.getUserId();
        Integer targetTrainerId = dto.getTrainerId() != null ? dto.getTrainerId() : session.getTrainerId();
        LocalDate targetDate = dto.getSessionDate() != null ? dto.getSessionDate() : session.getSessionDate();
        LocalTime targetStartTime = dto.getStartTime() != null ? dto.getStartTime() : session.getStartTime();
        LocalTime targetEndTime = targetStartTime.plusHours(1);

        if (dto.getUserId() != null && !dto.getUserId().equals(session.getUserId())) {
            Optional<UserMembershipEntity> targetMbs = membershipRepo.findByUserId(dto.getUserId());
            if (targetMbs.isPresent() && targetMbs.get().getTypeMembershipId() != null && targetMbs.get().getTypeMembershipId() == 1) {
                throw new IllegalArgumentException("El socio seleccionado tiene Membresía General. Las sesiones personalizadas solo aplican para membresías Personalizadas y VIP.");
            }
        }

        // Validate overlap if date, time, trainer, or client changed
        boolean timingChanged = !targetDate.equals(session.getSessionDate()) ||
                !targetStartTime.equals(session.getStartTime()) ||
                !targetTrainerId.equals(session.getTrainerId()) ||
                !targetUserId.equals(session.getUserId());

        if (timingChanged) {
            validateParticipants(targetUserId, targetTrainerId);
            if (!targetDate.equals(session.getSessionDate()) && targetDate.isBefore(LocalDate.now(COLOMBIA_ZONE))) {
                throw new IllegalArgumentException("No puedes reprogramar la sesión a una fecha pasada (" + targetDate + ").");
            }

            List<VipTrainingSessionEntity> overlappingTrainer = vipSessionRepo.findOverlappingTrainerSessions(
                    targetTrainerId, targetDate, targetStartTime, targetEndTime, session.getId());
            if (!overlappingTrainer.isEmpty()) {
                throw new IllegalArgumentException("El entrenador seleccionado ya tiene una sesión agendada que se cruza con este horario.");
            }

            List<VipTrainingSessionEntity> overlappingClient = vipSessionRepo.findOverlappingClientSessions(
                    targetUserId, targetDate, targetStartTime, targetEndTime, session.getId());
            if (!overlappingClient.isEmpty()) {
                throw new IllegalArgumentException("El socio ya tiene una sesión agendada que se cruza con este horario.");
            }

            validateNoGroupClassConflict(targetUserId, targetTrainerId, targetDate, targetStartTime, targetEndTime);
        }

        session.setUserId(targetUserId);
        session.setTrainerId(targetTrainerId);
        session.setSessionDate(targetDate);
        session.setStartTime(targetStartTime);
        session.setEndTime(targetEndTime);

        if (normalizedStatus != null) {
            session.setStatus(normalizedStatus);
        }
        if (dto.getNotes() != null) {
            session.setNotes(dto.getNotes().trim());
        }

        vipSessionRepo.save(session);

        // If user requested to update the whole series of future sessions
        if (Boolean.TRUE.equals(dto.getUpdateSeries()) && session.getRecurringGroupId() != null) {
            List<VipTrainingSessionEntity> futureSessions = vipSessionRepo.findByRecurringGroupIdAndSessionDateGreaterThanEqual(
                    session.getRecurringGroupId(), session.getSessionDate());
            for (VipTrainingSessionEntity futureSess : futureSessions) {
                if (!futureSess.getId().equals(session.getId())) {
                    if (dto.getNotes() != null) futureSess.setNotes(dto.getNotes().trim());
                    if (normalizedStatus != null && (normalizedStatus.equals("CANCELLED") || normalizedStatus.equals("SCHEDULED"))) {
                        futureSess.setStatus(normalizedStatus);
                    }
                }
            }
            vipSessionRepo.saveAll(futureSessions);
        }

        // Update dedicated trainer in user_membership
        updateDedicatedTrainer(targetUserId, targetTrainerId);

        return getSessionById(id);
    }

    /**
     * Delete a session. Supports deleting a single instance or the entire recurring series from this date forward.
     */
    @Transactional
    public void deleteSession(Integer id, Boolean deleteSeries) {
        VipTrainingSessionEntity session = vipSessionRepo.findById(id)
                .orElseThrow(() -> new NoSuchElementException("La sesión #" + id + " no existe."));

        if (Boolean.TRUE.equals(deleteSeries) && session.getRecurringGroupId() != null) {
            vipSessionRepo.deleteByRecurringGroupIdFromDate(session.getRecurringGroupId(), session.getSessionDate());
        } else {
            vipSessionRepo.deleteById(id);
        }
    }

    private DayOfWeek parseDayOfWeek(String s) {
        if (s == null) return DayOfWeek.MONDAY;
        String clean = s.trim().toUpperCase();
        switch (clean) {
            case "1": case "LUNES": case "LUN": case "MON": case "MONDAY": return DayOfWeek.MONDAY;
            case "2": case "MARTES": case "MAR": case "TUE": case "TUESDAY": return DayOfWeek.TUESDAY;
            case "3": case "MIERCOLES": case "MIÉRCOLES": case "MIE": case "MIÉ": case "WED": case "WEDNESDAY": return DayOfWeek.WEDNESDAY;
            case "4": case "JUEVES": case "JUE": case "THU": case "THURSDAY": return DayOfWeek.THURSDAY;
            case "5": case "VIERNES": case "VIE": case "FRI": case "FRIDAY": return DayOfWeek.FRIDAY;
            case "6": case "SABADO": case "SÁBADO": case "SAB": case "SÁB": case "SAT": case "SATURDAY": return DayOfWeek.SATURDAY;
            case "7": case "DOMINGO": case "DOM": case "SUN": case "SUNDAY": return DayOfWeek.SUNDAY;
            default: return DayOfWeek.valueOf(clean);
        }
    }

    private String normalizeStatus(String status) {
        if (status == null) return "SCHEDULED";
        String s = status.trim().toUpperCase();
        if (s.equals("REALIZADA") || s.equals("ASISTIO") || s.equals("ASISTIÓ") || s.equals("ATTENDED") || s.equals("COMPLETED")) {
            return "ATTENDED";
        }
        if (s.equals("AUSENTE") || s.equals("ABSENT") || s.equals("NO_SHOW")) {
            return "ABSENT";
        }
        if (s.equals("CANCELADA") || s.equals("CANCELLED") || s.equals("CANCELED")) {
            return "CANCELLED";
        }
        if (s.equals("AGENDADA") || s.equals("SCHEDULED")) {
            return "SCHEDULED";
        }
        throw new IllegalArgumentException("Estado de sesión inválido: '" + status + "'.");
    }

    private void validateParticipants(Integer userId, Integer trainerId) {
        if (userId.equals(trainerId)) {
            throw new IllegalArgumentException("El socio y el entrenador no pueden ser el mismo usuario.");
        }
        userRepo.findById(trainerId).ifPresent(trainer -> {
            if (trainer.getIdRol() != null && trainer.getIdRol() == 3) {
                throw new IllegalArgumentException("Un usuario con rol Cliente no puede ser asignado como entrenador.");
            }
        });
    }

    private boolean hasAnyGroupClassConflict(Integer userId, Integer trainerId, LocalDate date, LocalTime startTime, LocalTime endTime) {
        if (scheduleRepo == null) {
            return false;
        }
        LocalDateTime slotStart = LocalDateTime.of(date, startTime);
        LocalDateTime slotEnd = LocalDateTime.of(date, endTime);
        if (!scheduleRepo.findSchedulesByInstructorBetween(trainerId, slotStart, slotEnd).isEmpty()) {
            return true;
        }
        return !scheduleRepo.findOverlappingStudentSchedules(userId, slotStart, slotEnd).isEmpty();
    }

    private void validateNoGroupClassConflict(Integer userId, Integer trainerId, LocalDate date, LocalTime startTime, LocalTime endTime) {
        if (scheduleRepo == null) {
            return;
        }
        LocalDateTime slotStart = LocalDateTime.of(date, startTime);
        LocalDateTime slotEnd = LocalDateTime.of(date, endTime);
        List<ClassScheduleEntity> trainerClasses = scheduleRepo.findSchedulesByInstructorBetween(trainerId, slotStart, slotEnd);
        if (!trainerClasses.isEmpty()) {
            throw new IllegalArgumentException("El entrenador ya tiene una clase grupal programada en este horario (" + startTime + " - " + endTime + ").");
        }
        List<ClassScheduleEntity> clientClasses = scheduleRepo.findOverlappingStudentSchedules(userId, slotStart, slotEnd);
        if (!clientClasses.isEmpty()) {
            throw new IllegalArgumentException("El socio ya está inscrito en una clase grupal que se cruza con este horario (" + startTime + " - " + endTime + ").");
        }
    }

    private void updateDedicatedTrainer(Integer userId, Integer trainerId) {
        membershipRepo.findByUserId(userId).ifPresent(mbs -> {
            if (mbs.getTypeMembershipId() != null && mbs.getTypeMembershipId() == 1) {
                log.warn("Intento de asignar entrenador a socio con membresía general (userId={}). Omitido.", userId);
                return;
            }
            if (mbs.getTrainerId() == null || !mbs.getTrainerId().equals(trainerId)) {
                mbs.setTrainerId(trainerId);
                membershipRepo.save(mbs);
            }
        });
    }

    /**
     * Get list of clients who have VIP or Personalized memberships with their currently assigned dedicated trainer.
     */
    @Transactional(readOnly = true)
    public List<VipClientDetailDTO> getVipClients() {
        // Membership types 2 (Personalizado) and 3 (VIP Anual)
        List<UserMembershipEntity> vipMemberships = membershipRepo.findByTypeMembershipIdIn(Arrays.asList(2, 3));
        if (vipMemberships.isEmpty()) {
            return Collections.emptyList();
        }

        Set<Integer> participantIds = new HashSet<>();
        for (UserMembershipEntity mbs : vipMemberships) {
            if (mbs.getUserId() != null) participantIds.add(mbs.getUserId());
            if (mbs.getTrainerId() != null) participantIds.add(mbs.getTrainerId());
        }

        Map<Integer, UserProfileEntity> userMap = StreamSupport.stream(userRepo.findAllById(participantIds).spliterator(), false)
                .collect(Collectors.toMap(UserProfileEntity::getIdUser, Function.identity(), (a, b) -> a));

        Map<Integer, String> membershipTypeMap = StreamSupport.stream(membershipTypeRepo.findAll().spliterator(), false)
                .collect(Collectors.toMap(MembershipTypeEntity::getId, MembershipTypeEntity::getNameMembership, (a, b) -> a));

        return vipMemberships.stream().map(mbs -> {
            UserProfileEntity client = userMap.get(mbs.getUserId());
            UserProfileEntity trainer = mbs.getTrainerId() != null ? userMap.get(mbs.getTrainerId()) : null;

            String clientName = client != null ? (client.getNameUser() + " " + (client.getLastName() != null ? client.getLastName() : "")).trim() : "Socio #" + mbs.getUserId();
            String trainerName = trainer != null ? (trainer.getNameUser() + " " + (trainer.getLastName() != null ? trainer.getLastName() : "")).trim() : "Sin asignar";

            return VipClientDetailDTO.builder()
                    .userMembershipId(mbs.getId())
                    .userId(mbs.getUserId())
                    .clientName(clientName)
                    .clientEmail(client != null ? client.getEmail() : "")
                    .clientPhone(client != null ? client.getPhoneNumber() : "")
                    .membershipTypeId(mbs.getTypeMembershipId())
                    .membershipName(membershipTypeMap.getOrDefault(mbs.getTypeMembershipId(), "Membresía VIP"))
                    .expirationDate(mbs.getExpirationDate())
                    .active(mbs.getActive())
                    .assignedTrainerId(mbs.getTrainerId())
                    .assignedTrainerName(trainerName)
                    .build();
        }).collect(Collectors.toList());
    }

    /**
     * Assign or change the dedicated personal trainer for a client's membership.
     */
    @Transactional
    public boolean assignDedicatedTrainer(AssignTrainerDTO dto) {
        if (dto.getUserId() == null || dto.getTrainerId() == null) {
            throw new IllegalArgumentException("El socio y el entrenador son obligatorios.");
        }
        validateParticipants(dto.getUserId(), dto.getTrainerId());

        UserMembershipEntity mbs = membershipRepo.findByUserId(dto.getUserId())
                .orElseThrow(() -> new NoSuchElementException("No se encontró membresía registrada para el usuario #" + dto.getUserId()));

        if (mbs.getTypeMembershipId() != null && mbs.getTypeMembershipId() == 1) {
            throw new IllegalArgumentException("No es posible asignar un entrenador personalizado a un socio con Membresía General. Este beneficio es exclusivo de los planes Personalizado y VIP.");
        }

        mbs.setTrainerId(dto.getTrainerId());
        membershipRepo.save(mbs);
        return true;
    }

    private VipSessionDetailDTO mapToDetailDTO(
            VipTrainingSessionEntity s,
            Map<Integer, UserProfileEntity> userMap,
            Map<Integer, UserMembershipEntity> clientMembershipMap,
            Map<Integer, String> membershipTypeMap) {

        UserProfileEntity client = userMap.get(s.getUserId());
        UserProfileEntity trainer = userMap.get(s.getTrainerId());
        UserMembershipEntity mbs = clientMembershipMap.get(s.getUserId());

        String clientName = client != null ? (client.getNameUser() + " " + (client.getLastName() != null ? client.getLastName() : "")).trim() : "Socio #" + s.getUserId();
        String trainerName = trainer != null ? (trainer.getNameUser() + " " + (trainer.getLastName() != null ? trainer.getLastName() : "")).trim() : "Entrenador #" + s.getTrainerId();
        String membershipName = (mbs != null && mbs.getTypeMembershipId() != null)
                ? membershipTypeMap.getOrDefault(mbs.getTypeMembershipId(), "VIP / Personalizado")
                : "VIP / Personalizado";

        return VipSessionDetailDTO.builder()
                .sessionId(s.getId())
                .memberId(s.getUserId())
                .memberName(clientName)
                .memberEmail(client != null ? client.getEmail() : "")
                .memberPhone(client != null ? client.getPhoneNumber() : "")
                .membershipName(membershipName)
                .trainerId(s.getTrainerId())
                .trainerName(trainerName)
                .trainerEmail(trainer != null ? trainer.getEmail() : "")
                .sessionDate(s.getSessionDate())
                .startTime(s.getStartTime())
                .endTime(s.getEndTime())
                .durationMinutes(60)
                .status(s.getStatus())
                .notes(s.getNotes())
                .recurringGroupId(s.getRecurringGroupId())
                .isRecurring(s.getRecurringGroupId() != null)
                .createdAt(s.getCreatedAt())
                .build();
    }
}
