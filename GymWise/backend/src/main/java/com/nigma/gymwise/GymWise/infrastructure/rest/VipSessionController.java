package com.nigma.gymwise.GymWise.infrastructure.rest;

import com.nigma.gymwise.GymWise.application.UserService;
import com.nigma.gymwise.GymWise.application.VipSessionService;
import com.nigma.gymwise.GymWise.domain.model.UserProfile;
import com.nigma.gymwise.GymWise.infrastructure.dto.report.AssignTrainerDTO;
import com.nigma.gymwise.GymWise.infrastructure.dto.report.CreateVipSessionDTO;
import com.nigma.gymwise.GymWise.infrastructure.dto.report.UpdateVipSessionDTO;
import com.nigma.gymwise.GymWise.infrastructure.dto.report.VipClientDetailDTO;
import com.nigma.gymwise.GymWise.infrastructure.dto.report.VipSessionDetailDTO;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDate;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

@Slf4j
@RestController
@RequestMapping("/api/vip-sessions")
@RequiredArgsConstructor
@CrossOrigin(origins = "*")
public class VipSessionController {

    private final VipSessionService vipSessionService;
    private final UserService userService;

    @GetMapping
    public ResponseEntity<List<VipSessionDetailDTO>> getSessions(
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate startDate,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate endDate,
            @RequestParam(required = false) Integer trainerId,
            @RequestParam(required = false) Integer userId,
            @RequestParam(required = false) String status) {

        // If authenticated user is a trainer (Role 2) and hasn't specified trainerId, optionally default or let them view
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        Integer currentTrainerFilter = trainerId;

        if (auth != null && auth.getName() != null) {
            UserProfile profile = userService.findByEmailOrDocument(auth.getName());
            if (profile != null && profile.getIdRol() != null && profile.getIdRol() == 2 && currentTrainerFilter == null) {
                // By default, a trainer sees their own agenda unless requested otherwise
                currentTrainerFilter = profile.getIdUser();
            }
        }

        List<VipSessionDetailDTO> sessions = vipSessionService.getSessions(startDate, endDate, currentTrainerFilter, userId, status);
        return ResponseEntity.ok(sessions);
    }

    @GetMapping("/{id}")
    public ResponseEntity<VipSessionDetailDTO> getSessionById(@PathVariable Integer id) {
        return ResponseEntity.ok(vipSessionService.getSessionById(id));
    }

    @PostMapping
    public ResponseEntity<?> createSession(@RequestBody CreateVipSessionDTO dto) {
        try {
            VipSessionDetailDTO created = vipSessionService.createSession(dto);
            return new ResponseEntity<>(created, HttpStatus.CREATED);
        } catch (IllegalArgumentException e) {
            Map<String, String> err = new HashMap<>();
            err.put("error", e.getMessage());
            return ResponseEntity.badRequest().body(err);
        }
    }

    @PutMapping("/{id}")
    public ResponseEntity<?> updateSession(@PathVariable Integer id, @RequestBody UpdateVipSessionDTO dto) {
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        Integer currentUserId = null;
        Integer currentRoleId = null;

        if (auth != null && auth.getName() != null) {
            UserProfile profile = userService.findByEmailOrDocument(auth.getName());
            if (profile != null) {
                currentUserId = profile.getIdUser();
                currentRoleId = profile.getIdRol();
            }
        }

        try {
            VipSessionDetailDTO updated = vipSessionService.updateSession(id, dto, currentUserId, currentRoleId);
            return ResponseEntity.ok(updated);
        } catch (IllegalArgumentException e) {
            Map<String, String> err = new HashMap<>();
            err.put("error", e.getMessage());
            return ResponseEntity.badRequest().body(err);
        } catch (SecurityException e) {
            Map<String, String> err = new HashMap<>();
            err.put("error", e.getMessage());
            return new ResponseEntity<>(err, HttpStatus.FORBIDDEN);
        }
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Void> deleteSession(
            @PathVariable Integer id,
            @RequestParam(defaultValue = "false") Boolean deleteSeries) {
        vipSessionService.deleteSession(id, deleteSeries);
        return ResponseEntity.noContent().build();
    }

    @GetMapping("/vip-clients")
    public ResponseEntity<List<VipClientDetailDTO>> getVipClients() {
        return ResponseEntity.ok(vipSessionService.getVipClients());
    }

    @PutMapping("/assign-trainer")
    public ResponseEntity<?> assignTrainer(@RequestBody AssignTrainerDTO dto) {
        try {
            boolean ok = vipSessionService.assignDedicatedTrainer(dto);
            Map<String, Object> resp = new HashMap<>();
            resp.put("success", ok);
            resp.put("message", "Entrenador dedicado asignado correctamente.");
            return ResponseEntity.ok(resp);
        } catch (Exception e) {
            Map<String, String> err = new HashMap<>();
            err.put("error", e.getMessage());
            return ResponseEntity.badRequest().body(err);
        }
    }
}
