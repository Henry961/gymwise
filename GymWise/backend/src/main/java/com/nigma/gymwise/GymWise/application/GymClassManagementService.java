package com.nigma.gymwise.GymWise.application;

import com.nigma.gymwise.GymWise.infrastructure.adapter.IClassEnrollmentCrudRepository;
import com.nigma.gymwise.GymWise.infrastructure.adapter.IClassScheduleCrudRepository;
import com.nigma.gymwise.GymWise.infrastructure.adapter.IGymClassCrudRepository;
import com.nigma.gymwise.GymWise.infrastructure.adapter.IUserCrudRepository;
import com.nigma.gymwise.GymWise.infrastructure.adapter.IUserMembershipCrudRepository;
import com.nigma.gymwise.GymWise.infrastructure.adapter.IVipTrainingSessionCrudRepository;
import com.nigma.gymwise.GymWise.infrastructure.dto.ClassEnrollmentDTO;
import com.nigma.gymwise.GymWise.infrastructure.dto.ClassScheduleDTO;
import com.nigma.gymwise.GymWise.infrastructure.entity.ClassEnrollmentEntity;
import com.nigma.gymwise.GymWise.infrastructure.entity.ClassScheduleEntity;
import com.nigma.gymwise.GymWise.infrastructure.entity.GymClassEntity;
import com.nigma.gymwise.GymWise.infrastructure.entity.UserMembershipEntity;
import com.nigma.gymwise.GymWise.infrastructure.entity.UserProfileEntity;
import com.nigma.gymwise.GymWise.infrastructure.entity.VipTrainingSessionEntity;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.sql.Timestamp;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

@Service
public class GymClassManagementService {

    private static final ZoneId COLOMBIA_ZONE = ZoneId.of("America/Bogota");
    private static final DateTimeFormatter TIME_FMT = DateTimeFormatter.ofPattern("HH:mm");

    private final IGymClassCrudRepository gymClassRepo;
    private final IClassScheduleCrudRepository scheduleRepo;
    private final IClassEnrollmentCrudRepository enrollmentRepo;
    private final IUserCrudRepository userRepo;
    private final IVipTrainingSessionCrudRepository vipSessionRepo;
    private final IUserMembershipCrudRepository membershipRepo;
    private final UploadFile uploadFile;

    public GymClassManagementService(IGymClassCrudRepository gymClassRepo,
                                      IClassScheduleCrudRepository scheduleRepo,
                                      IClassEnrollmentCrudRepository enrollmentRepo,
                                      IUserCrudRepository userRepo,
                                      IVipTrainingSessionCrudRepository vipSessionRepo,
                                      IUserMembershipCrudRepository membershipRepo,
                                      UploadFile uploadFile) {
        this.gymClassRepo = gymClassRepo;
        this.scheduleRepo = scheduleRepo;
        this.enrollmentRepo = enrollmentRepo;
        this.userRepo = userRepo;
        this.vipSessionRepo = vipSessionRepo;
        this.membershipRepo = membershipRepo;
        this.uploadFile = uploadFile;
    }

    // ==========================================
    // 1. Gym Class Catalog
    // ==========================================
    public List<GymClassEntity> getAllGymClasses() {
        return gymClassRepo.findAll();
    }

    public Optional<GymClassEntity> getGymClassById(Integer id) {
        return gymClassRepo.findById(id);
    }

    public GymClassEntity saveGymClass(GymClassEntity gymClass) {
        validateAndPrepareCatalogItem(gymClass);
        return gymClassRepo.save(gymClass);
    }

    public GymClassEntity saveGymClass(GymClassEntity gymClass, org.springframework.web.multipart.MultipartFile image) throws java.io.IOException {
        validateAndPrepareCatalogItem(gymClass);
        if (image != null && !image.isEmpty()) {
            String uploaded = uploadFile.upload(image);
            if (uploaded != null && !uploaded.isBlank() && !uploaded.equals("default.jpg")) {
                gymClass.setUrlImg(uploaded);
            }
        }
        return gymClassRepo.save(gymClass);
    }

    private void validateAndPrepareCatalogItem(GymClassEntity gymClass) {
        if (gymClass == null || gymClass.getClassName() == null || gymClass.getClassName().isBlank()) {
            throw new IllegalArgumentException("El nombre de la disciplina es obligatorio.");
        }
        String normalizedName = gymClass.getClassName().trim();
        gymClass.setClassName(normalizedName);
        if (gymClass.getDescription() == null || gymClass.getDescription().isBlank()) {
            throw new IllegalArgumentException("La descripción de la disciplina es obligatoria.");
        }
        gymClass.setDescription(gymClass.getDescription().trim());

        boolean duplicate = gymClassRepo.findAll().stream()
                .anyMatch(existing -> existing.getClassName() != null
                        && existing.getClassName().trim().equalsIgnoreCase(normalizedName)
                        && (gymClass.getId() == null || !existing.getId().equals(gymClass.getId())));
        if (duplicate) {
            throw new IllegalArgumentException("Ya existe una disciplina registrada con el nombre '" + normalizedName + "'.");
        }

        if (gymClass.getId() != null && (gymClass.getUrlImg() == null || gymClass.getUrlImg().isBlank())) {
            gymClassRepo.findById(gymClass.getId()).ifPresent(existing -> gymClass.setUrlImg(existing.getUrlImg()));
        }
    }

    public void deleteGymClass(Integer id) {
        gymClassRepo.deleteById(id);
    }

    // ==========================================
    // 2. Class Schedules
    // ==========================================
    public List<ClassScheduleDTO> getAllSchedules() {
        List<Object[]> rows = scheduleRepo.findAllSchedulesDetailed();
        List<ClassScheduleDTO> result = new ArrayList<>();
        for (Object[] r : rows) {
            result.add(mapRowToScheduleDTO(r));
        }
        return result;
    }

    public Optional<ClassScheduleDTO> getScheduleById(Integer id) {
        List<Object[]> rows = scheduleRepo.findScheduleDetailedById(id);
        if (rows != null && !rows.isEmpty()) {
            return Optional.of(mapRowToScheduleDTO(rows.get(0)));
        }
        return Optional.empty();
    }

    /**
     * Crea o actualiza una sesión de clase grupal validando integridad, aforo y ausencia de cruces
     * horarios del instructor, la sala y la agenda VIP.
     */
    @Transactional
    public ClassScheduleEntity saveSchedule(ClassScheduleEntity schedule) {
        if (schedule == null) {
            throw new IllegalArgumentException("Los datos de la sesión son obligatorios.");
        }
        if (schedule.getId() != null && !scheduleRepo.existsById(schedule.getId())) {
            throw new IllegalArgumentException("La sesión programada que intentas editar no existe.");
        }
        if (schedule.getClassId() == null || !gymClassRepo.existsById(schedule.getClassId())) {
            throw new IllegalArgumentException("La disciplina seleccionada no es válida o no existe en el catálogo.");
        }
        if (schedule.getInstructorId() == null) {
            throw new IllegalArgumentException("Debes seleccionar un instructor para la clase.");
        }
        UserProfileEntity instructor = userRepo.findById(schedule.getInstructorId())
                .orElseThrow(() -> new IllegalArgumentException("El instructor seleccionado no existe."));
        if (instructor.getIdRol() != null && instructor.getIdRol() == 3) {
            throw new IllegalArgumentException("Un usuario con rol Cliente no puede ser asignado como instructor de clase.");
        }
        if (schedule.getRoom() == null || schedule.getRoom().isBlank()) {
            throw new IllegalArgumentException("La sala o ubicación de la clase es obligatoria.");
        }
        String normalizedRoom = schedule.getRoom().trim();
        schedule.setRoom(normalizedRoom);

        if (schedule.getMaxCapacity() == null || schedule.getMaxCapacity() < 1 || schedule.getMaxCapacity() > 100) {
            throw new IllegalArgumentException("El aforo máximo debe estar entre 1 y 100 cupos.");
        }
        if (schedule.getStartTime() == null || schedule.getEndTime() == null) {
            throw new IllegalArgumentException("Las fechas de inicio y fin son obligatorias.");
        }
        LocalDate tomorrow = LocalDate.now(COLOMBIA_ZONE).plusDays(1);
        if (schedule.getStartTime().toLocalDate().isBefore(tomorrow)) {
            throw new IllegalArgumentException("La clase debe programarse a partir del día de mañana (" + tomorrow + ").");
        }
        if (!schedule.getEndTime().isAfter(schedule.getStartTime())) {
            throw new IllegalArgumentException("La hora de fin debe ser posterior a la hora de inicio.");
        }

        if (schedule.getId() != null) {
            long enrolledCount = enrollmentRepo.countByScheduleId(schedule.getId());
            if (schedule.getMaxCapacity() < enrolledCount) {
                throw new IllegalArgumentException("No puedes reducir el aforo máximo a " + schedule.getMaxCapacity()
                        + " porque ya hay " + enrolledCount + " socio(s) inscrito(s).");
            }
        }

        // 1. Validar que el instructor no tenga otra clase grupal cruzada en el mismo horario
        List<ClassScheduleEntity> instructorConflicts = scheduleRepo.findOverlappingInstructorSchedules(
                schedule.getInstructorId(), schedule.getStartTime(), schedule.getEndTime(), schedule.getId());
        if (!instructorConflicts.isEmpty()) {
            ClassScheduleEntity conflict = instructorConflicts.get(0);
            String conflictRange = conflict.getStartTime().toLocalTime().format(TIME_FMT)
                    + " - " + conflict.getEndTime().toLocalTime().format(TIME_FMT);
            String instructorName = ((instructor.getNameUser() != null ? instructor.getNameUser() : "") + " "
                    + (instructor.getLastName() != null ? instructor.getLastName() : "")).trim();
            throw new IllegalArgumentException("El instructor " + instructorName
                    + " ya tiene otra clase programada que se cruza en ese horario (" + conflictRange
                    + " en " + conflict.getRoom() + ").");
        }

        // 2. Validar que el instructor no tenga una sesión VIP 1-a-1 activa en el mismo horario
        validateInstructorVipOverlap(schedule.getInstructorId(), schedule.getStartTime(), schedule.getEndTime());

        // 3. Validar que la sala no esté ocupada por otra clase en el mismo horario
        List<ClassScheduleEntity> roomConflicts = scheduleRepo.findOverlappingRoomSchedules(
                normalizedRoom, schedule.getStartTime(), schedule.getEndTime(), schedule.getId());
        if (!roomConflicts.isEmpty()) {
            ClassScheduleEntity conflict = roomConflicts.get(0);
            String conflictRange = conflict.getStartTime().toLocalTime().format(TIME_FMT)
                    + " - " + conflict.getEndTime().toLocalTime().format(TIME_FMT);
            throw new IllegalArgumentException("La sala '" + normalizedRoom
                    + "' ya está reservada para otra clase en ese horario (" + conflictRange + ").");
        }

        return scheduleRepo.save(schedule);
    }

    private void validateInstructorVipOverlap(Integer instructorId, LocalDateTime classStart, LocalDateTime classEnd) {
        LocalDate dateCursor = classStart.toLocalDate();
        LocalDate endDate = classEnd.toLocalDate();
        while (!dateCursor.isAfter(endDate)) {
            List<VipTrainingSessionEntity> vipSessions = vipSessionRepo.findByTrainerIdAndSessionDateOrderByStartTimeAsc(instructorId, dateCursor);
            for (VipTrainingSessionEntity vip : vipSessions) {
                if ("CANCELLED".equalsIgnoreCase(vip.getStatus()) || vip.getStartTime() == null || vip.getEndTime() == null) {
                    continue;
                }
                LocalDateTime vipStart = LocalDateTime.of(dateCursor, vip.getStartTime());
                LocalDateTime vipEnd = LocalDateTime.of(dateCursor, vip.getEndTime());
                if (vipStart.isBefore(classEnd) && vipEnd.isAfter(classStart)) {
                    throw new IllegalArgumentException("El instructor ya tiene una sesión VIP 1-a-1 agendada el "
                            + dateCursor + " de " + vip.getStartTime().format(TIME_FMT) + " a " + vip.getEndTime().format(TIME_FMT) + ".");
                }
            }
            dateCursor = dateCursor.plusDays(1);
        }
    }

    public void deleteSchedule(Integer id) {
        scheduleRepo.deleteById(id);
    }

    // ==========================================
    // 3. Class Enrollments & Attendance
    // ==========================================
    public List<ClassEnrollmentDTO> getEnrollmentsBySchedule(Integer scheduleId) {
        List<Object[]> rows = enrollmentRepo.findEnrollmentsByScheduleId(scheduleId);
        List<ClassEnrollmentDTO> list = new ArrayList<>();
        for (Object[] r : rows) {
            ClassEnrollmentDTO dto = new ClassEnrollmentDTO();
            dto.setId(((Number) r[0]).intValue());
            dto.setScheduleId(((Number) r[1]).intValue());
            dto.setUserId(((Number) r[2]).intValue());
            dto.setUserName(r[3] != null ? r[3].toString() : "");
            dto.setUserEmail(r[4] != null ? r[4].toString() : "");
            dto.setUserImg(r[5] != null ? r[5].toString() : "");
            if (r[6] instanceof Timestamp) {
                dto.setEnrollmentDate(((Timestamp) r[6]).toLocalDateTime());
            } else if (r[6] instanceof LocalDateTime) {
                dto.setEnrollmentDate((LocalDateTime) r[6]);
            }
            dto.setAttended(r[7] != null && Boolean.parseBoolean(r[7].toString()));
            list.add(dto);
        }
        return list;
    }

    @Transactional
    public ClassEnrollmentEntity enrollUser(Integer scheduleId, Integer userId) {
        ClassScheduleEntity schedule = scheduleRepo.findById(scheduleId)
                .orElseThrow(() -> new IllegalArgumentException("La sesión programada no existe"));

        if (!userRepo.existsById(userId)) {
            throw new IllegalArgumentException("El socio indicado no existe.");
        }

        if (membershipRepo != null) {
            membershipRepo.findByUserId(userId).ifPresent(mbs -> {
                if (Boolean.FALSE.equals(mbs.getActive())) {
                    throw new IllegalStateException("No se puede inscribir al socio porque su membresía se encuentra INACTIVA. Debe renovar para reservar clases.");
                }
                if (mbs.getExpirationDate() != null && mbs.getExpirationDate().isBefore(LocalDate.now(COLOMBIA_ZONE))) {
                    throw new IllegalStateException("No se puede inscribir al socio porque su membresía se encuentra VENCIDA. Debe renovar para reservar clases.");
                }
            });
        }

        LocalDateTime cutoff = schedule.getEndTime() != null ? schedule.getEndTime() : schedule.getStartTime();
        if (cutoff != null && cutoff.isBefore(LocalDateTime.now(COLOMBIA_ZONE))) {
            throw new IllegalStateException("No se puede inscribir socios a una clase que ya ha finalizado.");
        }

        if (enrollmentRepo.existsByScheduleIdAndUserId(scheduleId, userId)) {
            throw new IllegalStateException("El socio ya está inscrito en esta clase.");
        }

        if (schedule.getStartTime() != null && schedule.getEndTime() != null) {
            List<ClassScheduleEntity> studentConflicts = scheduleRepo.findOverlappingStudentSchedules(
                    userId, schedule.getStartTime(), schedule.getEndTime());
            boolean hasOtherClassOverlap = studentConflicts.stream().anyMatch(s -> !s.getId().equals(scheduleId));
            if (hasOtherClassOverlap) {
                throw new IllegalStateException("El socio ya está inscrito en otra clase grupal que se cruza en este horario.");
            }

            List<VipTrainingSessionEntity> studentVipSessions = vipSessionRepo.findByUserIdOrderBySessionDateDescStartTimeAsc(userId);
            for (VipTrainingSessionEntity vip : studentVipSessions) {
                if ("CANCELLED".equalsIgnoreCase(vip.getStatus()) || vip.getSessionDate() == null || vip.getStartTime() == null || vip.getEndTime() == null) {
                    continue;
                }
                LocalDateTime vipStart = LocalDateTime.of(vip.getSessionDate(), vip.getStartTime());
                LocalDateTime vipEnd = LocalDateTime.of(vip.getSessionDate(), vip.getEndTime());
                if (vipStart.isBefore(schedule.getEndTime()) && vipEnd.isAfter(schedule.getStartTime())) {
                    throw new IllegalStateException("El socio ya tiene una sesión VIP agendada en ese horario (" + vip.getSessionDate() + " " + vip.getStartTime().format(TIME_FMT) + ").");
                }
            }
        }

        long count = enrollmentRepo.countByScheduleId(scheduleId);
        if (schedule.getMaxCapacity() != null && count >= schedule.getMaxCapacity()) {
            throw new IllegalStateException("La clase ha alcanzado su capacidad máxima (" + schedule.getMaxCapacity() + " cupos).");
        }

        ClassEnrollmentEntity enrollment = new ClassEnrollmentEntity();
        enrollment.setScheduleId(scheduleId);
        enrollment.setUserId(userId);
        enrollment.setEnrollmentDate(LocalDateTime.now(COLOMBIA_ZONE));
        enrollment.setAttended(false);

        return enrollmentRepo.save(enrollment);
    }

    @Transactional
    public void unenroll(Integer enrollmentId) {
        ClassEnrollmentEntity enrollment = enrollmentRepo.findById(enrollmentId)
                .orElseThrow(() -> new IllegalArgumentException("Inscripción no encontrada"));

        ClassScheduleEntity schedule = scheduleRepo.findById(enrollment.getScheduleId()).orElse(null);
        if (schedule != null) {
            LocalDateTime cutoff = schedule.getEndTime() != null ? schedule.getEndTime() : schedule.getStartTime();
            if (cutoff != null && cutoff.isBefore(LocalDateTime.now(COLOMBIA_ZONE))) {
                throw new IllegalStateException("No se puede desinscribir socios de una clase que ya ha finalizado.");
            }
        }

        enrollmentRepo.delete(enrollment);
    }

    @Transactional
    public ClassEnrollmentDTO toggleAttendance(Integer enrollmentId) {
        ClassEnrollmentEntity entity = enrollmentRepo.findById(enrollmentId)
                .orElseThrow(() -> new IllegalArgumentException("Inscripción no encontrada"));
        boolean current = entity.getAttended() != null && entity.getAttended();
        entity.setAttended(!current);
        enrollmentRepo.save(entity);

        UserProfileEntity user = userRepo.findById(entity.getUserId()).orElse(null);
        ClassEnrollmentDTO dto = new ClassEnrollmentDTO();
        dto.setId(entity.getId());
        dto.setScheduleId(entity.getScheduleId());
        dto.setUserId(entity.getUserId());
        dto.setUserName(user != null ? user.getNameUser() + " " + user.getLastName() : "Usuario");
        dto.setUserEmail(user != null ? user.getEmail() : "");
        dto.setUserImg(user != null ? user.getUrlImg() : "");
        dto.setEnrollmentDate(entity.getEnrollmentDate());
        dto.setAttended(entity.getAttended());
        return dto;
    }

    // ==========================================
    // 4. Instructors & Clients
    // ==========================================
    public List<UserProfileEntity> getInstructors() {
        return userRepo.findTrainers();
    }

    public List<UserProfileEntity> getClients() {
        return userRepo.findClients();
    }

    private ClassScheduleDTO mapRowToScheduleDTO(Object[] r) {
        ClassScheduleDTO dto = new ClassScheduleDTO();
        dto.setId(((Number) r[0]).intValue());
        dto.setClassId(((Number) r[1]).intValue());
        dto.setClassName(r[2] != null ? r[2].toString() : "");
        dto.setInstructorId(r[3] != null ? ((Number) r[3]).intValue() : null);
        dto.setInstructorName(r[4] != null ? r[4].toString() : "Instructor");
        dto.setInstructorImg(r[5] != null ? r[5].toString() : "");
        if (r[6] instanceof Timestamp) {
            dto.setStartTime(((Timestamp) r[6]).toLocalDateTime());
        } else if (r[6] instanceof LocalDateTime) {
            dto.setStartTime((LocalDateTime) r[6]);
        }
        if (r[7] instanceof Timestamp) {
            dto.setEndTime(((Timestamp) r[7]).toLocalDateTime());
        } else if (r[7] instanceof LocalDateTime) {
            dto.setEndTime((LocalDateTime) r[7]);
        }
        dto.setRoom(r[8] != null ? r[8].toString() : "Sala Principal");
        dto.setMaxCapacity(r[9] != null ? ((Number) r[9]).intValue() : 20);
        dto.setEnrolledCount(r[10] != null ? ((Number) r[10]).intValue() : 0);
        return dto;
    }
}
