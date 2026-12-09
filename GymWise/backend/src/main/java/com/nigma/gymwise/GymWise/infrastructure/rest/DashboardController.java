package com.nigma.gymwise.GymWise.infrastructure.rest;

import com.nigma.gymwise.GymWise.application.DashboardService;
import com.nigma.gymwise.GymWise.infrastructure.dto.dashboard.ClientDashboardOverviewDTO;
import com.nigma.gymwise.GymWise.infrastructure.dto.dashboard.DashboardOverviewDTO;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.security.Principal;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/dashboard")
public class DashboardController {

    private final DashboardService dashboardService;

    public DashboardController(DashboardService dashboardService) {
        this.dashboardService = dashboardService;
    }

    @GetMapping("/overview")
    public ResponseEntity<DashboardOverviewDTO> getOverview() {
        return ResponseEntity.ok(dashboardService.getOverview());
    }

    @GetMapping("/client-overview")
    public ResponseEntity<ClientDashboardOverviewDTO> getClientOverview(Principal principal) {
        String username = principal != null ? principal.getName() : "";
        return ResponseEntity.ok(dashboardService.getClientOverview(username));
    }

    @GetMapping("/biometrics/{userId}")
    public ResponseEntity<?> getUserBiometrics(@PathVariable Integer userId) {
        try {
            return ResponseEntity.ok(dashboardService.getUserBiometricsAndRoutine(userId));
        } catch (Exception ex) {
            return ResponseEntity.badRequest().body(Map.of("message", ex.getMessage()));
        }
    }

    @PostMapping("/biometrics/{userId}")
    public ResponseEntity<?> saveUserBiometrics(
            @PathVariable Integer userId,
            @RequestBody Map<String, Object> payload) {
        try {
            return ResponseEntity.ok(dashboardService.saveBiometricsAndGenerateRoutine(userId, payload));
        } catch (Exception ex) {
            return ResponseEntity.badRequest().body(Map.of("message", ex.getMessage()));
        }
    }

    @PostMapping("/check-in")
    public ResponseEntity<?> registerCheckIn(
            @RequestBody(required = false) Map<String, String> payload,
            Principal principal) {
        try {
            String identifier = payload != null ? payload.get("identifier") : null;
            String authUser = principal != null ? principal.getName() : "";
            return ResponseEntity.ok(dashboardService.registerCheckIn(identifier, authUser));
        } catch (Exception ex) {
            return ResponseEntity.badRequest().body(Map.of("message", ex.getMessage()));
        }
    }

    @PostMapping("/client-renew")
    public ResponseEntity<?> renewClientMembership(
            @RequestBody Map<String, Object> payload,
            Principal principal) {
        try {
            String authUser = principal != null ? principal.getName() : "";
            return ResponseEntity.ok(dashboardService.renewClientMembership(authUser, payload));
        } catch (Exception ex) {
            return ResponseEntity.badRequest().body(Map.of("message", ex.getMessage()));
        }
    }

    @GetMapping("/notifications")
    public ResponseEntity<List<Map<String, Object>>> getNotifications(Principal principal) {
        String authUser = principal != null ? principal.getName() : "";
        return ResponseEntity.ok(dashboardService.getNotificationsForUser(authUser));
    }
}
