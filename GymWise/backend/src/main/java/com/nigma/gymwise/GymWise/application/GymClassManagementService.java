package com.nigma.gymwise.GymWise.application;

import com.nigma.gymwise.GymWise.infrastructure.adapter.IClassEnrollmentCrudRepository;
import com.nigma.gymwise.GymWise.infrastructure.adapter.IClassScheduleCrudRepository;
import com.nigma.gymwise.GymWise.infrastructure.adapter.IGymClassCrudRepository;
import com.nigma.gymwise.GymWise.infrastructure.adapter.IUserCrudRepository;
import com.nigma.gymwise.GymWise.infrastructure.dto.ClassEnrollmentDTO;
import com.nigma.gymwise.GymWise.infrastructure.dto.ClassScheduleDTO;
import com.nigma.gymwise.GymWise.infrastructure.entity.ClassEnrollmentEntity;
import com.nigma.gymwise.GymWise.infrastructure.entity.ClassScheduleEntity;
import com.nigma.gymwise.GymWise.infrastructure.entity.GymClassEntity;
import com.nigma.gymwise.GymWise.infrastructure.entity.UserProfileEntity;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.sql.Timestamp;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

@Service
public class GymClassManagementService {

    private final IGymClassCrudRepository gymClassRepo;
    private final IClassScheduleCrudRepository scheduleRepo;
    private final IClassEnrollmentCrudRepository enrollmentRepo;
    private final IUserCrudRepository userRepo;
    private final UploadFile uploadFile;

    public GymClassManagementService(IGymClassCrudRepository gymClassRepo,
                                      IClassScheduleCrudRepository scheduleRepo,
                                      IClassEnrollmentCrudRepository enrollmentRepo,
                                      IUserCrudRepository userRepo,
                                      UploadFile uploadFile) {
        this.gymClassRepo = gymClassRepo;
        this.scheduleRepo = scheduleRepo;
        this.enrollmentRepo = enrollmentRepo;
        this.userRepo = userRepo;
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
        if (gymClass.getId() != null && (gymClass.getUrlImg() == null || gymClass.getUrlImg().isBlank())) {
            gymClassRepo.findById(gymClass.getId()).ifPresent(existing -> {
                gymClass.setUrlImg(existing.getUrlImg());
            });
        }
        return gymClassRepo.save(gymClass);
    }

    public GymClassEntity saveGymClass(GymClassEntity gymClass, org.springframework.web.multipart.MultipartFile image) throws java.io.IOException {
        if (image != null && !image.isEmpty()) {
            String uploaded = uploadFile.upload(image);
            if (uploaded != null && !uploaded.isBlank() && !uploaded.equals("default.jpg")) {
                gymClass.setUrlImg(uploaded);
            }
        } else if (gymClass.getId() != null && (gymClass.getUrlImg() == null || gymClass.getUrlImg().isBlank())) {
            gymClassRepo.findById(gymClass.getId()).ifPresent(existing -> {
                gymClass.setUrlImg(existing.getUrlImg());
            });
        }
        return gymClassRepo.save(gymClass);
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

    public ClassScheduleEntity saveSchedule(ClassScheduleEntity schedule) {
        if (schedule.getStartTime() == null || schedule.getEndTime() == null) {
            throw new IllegalArgumentException("Las fechas de inicio y fin son obligatorias.");
        }
        LocalDate tomorrow = LocalDate.now().plusDays(1);
        if (schedule.getStartTime().toLocalDate().isBefore(tomorrow)) {
            throw new IllegalArgumentException("La clase debe programarse a partir del día de mañana (" + tomorrow + ").");
        }
        if (schedule.getEndTime().isBefore(schedule.getStartTime()) || schedule.getEndTime().isEqual(schedule.getStartTime())) {
            throw new IllegalArgumentException("La hora de fin debe ser posterior a la hora de inicio.");
        }
        return scheduleRepo.save(schedule);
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

        LocalDateTime cutoff = schedule.getEndTime() != null ? schedule.getEndTime() : schedule.getStartTime();
        if (cutoff != null && cutoff.isBefore(LocalDateTime.now())) {
            throw new IllegalStateException("No se puede inscribir socios a una clase que ya ha finalizado.");
        }

        if (enrollmentRepo.existsByScheduleIdAndUserId(scheduleId, userId)) {
            throw new IllegalStateException("El socio ya está inscrito en esta clase.");
        }

        long count = enrollmentRepo.countByScheduleId(scheduleId);
        if (schedule.getMaxCapacity() != null && count >= schedule.getMaxCapacity()) {
            throw new IllegalStateException("La clase ha alcanzado su capacidad máxima (" + schedule.getMaxCapacity() + " cupos).");
        }

        ClassEnrollmentEntity enrollment = new ClassEnrollmentEntity();
        enrollment.setScheduleId(scheduleId);
        enrollment.setUserId(userId);
        enrollment.setEnrollmentDate(LocalDateTime.now());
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
            if (cutoff != null && cutoff.isBefore(LocalDateTime.now())) {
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
