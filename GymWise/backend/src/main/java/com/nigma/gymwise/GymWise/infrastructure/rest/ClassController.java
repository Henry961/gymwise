package com.nigma.gymwise.GymWise.infrastructure.rest;

import com.nigma.gymwise.GymWise.application.GymClassManagementService;
import com.nigma.gymwise.GymWise.application.UserService;
import com.nigma.gymwise.GymWise.domain.model.UserProfile;
import com.nigma.gymwise.GymWise.infrastructure.dto.ClassEnrollmentDTO;
import com.nigma.gymwise.GymWise.infrastructure.dto.ClassScheduleDTO;
import com.nigma.gymwise.GymWise.infrastructure.entity.ClassEnrollmentEntity;
import com.nigma.gymwise.GymWise.infrastructure.entity.ClassScheduleEntity;
import com.nigma.gymwise.GymWise.infrastructure.entity.GymClassEntity;
import com.nigma.gymwise.GymWise.infrastructure.entity.UserProfileEntity;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;
import tools.jackson.databind.DeserializationFeature;
import tools.jackson.databind.ObjectMapper;
import tools.jackson.databind.json.JsonMapper;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/classes")
public class ClassController {

    private final GymClassManagementService classService;
    private final UserService userService;

    public ClassController(GymClassManagementService classService, UserService userService) {
        this.classService = classService;
        this.userService = userService;
    }

    // ==========================================
    // 1. Catalog
    // ==========================================
    @GetMapping("/catalog")
    public List<GymClassEntity> getAllCatalog() {
        return classService.getAllGymClasses();
    }

    @PostMapping(value = "/catalog", consumes = org.springframework.http.MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<?> saveCatalogJson(@RequestBody GymClassEntity entity) {
        try {
            return ResponseEntity.ok(classService.saveGymClass(entity));
        } catch (IllegalArgumentException e) {
            return ResponseEntity.badRequest().body(Map.of("message", e.getMessage()));
        }
    }

    @PostMapping(value = "/catalog", consumes = org.springframework.http.MediaType.MULTIPART_FORM_DATA_VALUE)
    public ResponseEntity<?> saveCatalogMultipart(
            @RequestPart("gymClass") String gymClassJson,
            @RequestPart(value = "image", required = false) org.springframework.web.multipart.MultipartFile image) throws java.io.IOException {
        try {
            ObjectMapper mapper = JsonMapper.builder()
                    .disable(DeserializationFeature.FAIL_ON_UNKNOWN_PROPERTIES)
                    .findAndAddModules()
                    .build();
            GymClassEntity entity = mapper.readValue(gymClassJson, GymClassEntity.class);
            return ResponseEntity.ok(classService.saveGymClass(entity, image));
        } catch (IllegalArgumentException e) {
            return ResponseEntity.badRequest().body(Map.of("message", e.getMessage()));
        }
    }

    @DeleteMapping("/catalog/{id}")
    public ResponseEntity<Void> deleteCatalog(@PathVariable Integer id) {
        classService.deleteGymClass(id);
        return ResponseEntity.noContent().build();
    }

    // ==========================================
    // 2. Schedules
    // ==========================================
    @GetMapping("/schedules")
    public List<ClassScheduleDTO> getAllSchedules() {
        return classService.getAllSchedules();
    }

    @GetMapping("/schedules/{id}")
    public ResponseEntity<ClassScheduleDTO> getScheduleById(@PathVariable Integer id) {
        return classService.getScheduleById(id)
                .map(ResponseEntity::ok)
                .orElse(ResponseEntity.notFound().build());
    }

    @PostMapping("/schedules")
    public ResponseEntity<?> createSchedule(@RequestBody ClassScheduleEntity entity) {
        try {
            return ResponseEntity.ok(classService.saveSchedule(entity));
        } catch (IllegalArgumentException e) {
            return ResponseEntity.badRequest().body(Map.of("message", e.getMessage()));
        }
    }

    @PutMapping("/schedules/{id}")
    public ResponseEntity<?> updateSchedule(@PathVariable Integer id, @RequestBody ClassScheduleEntity entity) {
        try {
            entity.setId(id);
            return ResponseEntity.ok(classService.saveSchedule(entity));
        } catch (IllegalArgumentException e) {
            return ResponseEntity.badRequest().body(Map.of("message", e.getMessage()));
        }
    }

    @DeleteMapping("/schedules/{id}")
    public ResponseEntity<Void> deleteSchedule(@PathVariable Integer id) {
        classService.deleteSchedule(id);
        return ResponseEntity.noContent().build();
    }

    // ==========================================
    // 3. Enrollments & Attendance
    // ==========================================
    @GetMapping("/schedules/{id}/enrollments")
    public List<ClassEnrollmentDTO> getEnrollments(@PathVariable Integer id) {
        return classService.getEnrollmentsBySchedule(id);
    }

    @PostMapping("/schedules/{id}/enroll")
    public ResponseEntity<?> enrollUser(@PathVariable Integer id,
                                         @RequestBody(required = false) Map<String, Integer> payload,
                                         Authentication authentication) {
        try {
            Integer userId = (payload != null) ? payload.get("userId") : null;
            if (userId == null && authentication != null) {
                UserProfile profile = userService.findByEmailOrDocument(authentication.getName());
                if (profile != null) {
                    userId = profile.getIdUser();
                }
            }
            if (userId == null) {
                return ResponseEntity.badRequest().body(Map.of("message", "userId es requerido"));
            }
            ClassEnrollmentEntity enrollment = classService.enrollUser(id, userId);
            return ResponseEntity.ok(enrollment);
        } catch (IllegalStateException | IllegalArgumentException e) {
            return ResponseEntity.badRequest().body(Map.of("message", e.getMessage()));
        }
    }

    @DeleteMapping("/enrollments/{id}")
    public ResponseEntity<?> unenroll(@PathVariable Integer id) {
        try {
            classService.unenroll(id);
            return ResponseEntity.noContent().build();
        } catch (IllegalStateException | IllegalArgumentException e) {
            return ResponseEntity.badRequest().body(Map.of("message", e.getMessage()));
        }
    }

    @PutMapping("/enrollments/{id}/attendance")
    public ResponseEntity<?> toggleAttendance(@PathVariable Integer id) {
        try {
            ClassEnrollmentDTO updated = classService.toggleAttendance(id);
            return ResponseEntity.ok(updated);
        } catch (IllegalArgumentException e) {
            return ResponseEntity.notFound().build();
        }
    }

    // ==========================================
    // 4. Instructors & Clients
    // ==========================================
    @GetMapping("/instructors")
    public List<UserProfileEntity> getInstructors() {
        return classService.getInstructors();
    }

    @GetMapping("/clients")
    public List<UserProfileEntity> getClients() {
        return classService.getClients();
    }
}
