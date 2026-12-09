package com.nigma.gymwise.GymWise.infrastructure.rest;

import com.nigma.gymwise.GymWise.application.MachineMaintenanceService;
import com.nigma.gymwise.GymWise.infrastructure.entity.MachineMaintenanceEntity;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/machinemaintenance")
@CrossOrigin(origins = {"http://localhost:4200", "https://gymwise.app"})
public class MachineMaintenanceController {

    private final MachineMaintenanceService maintenanceService;

    public MachineMaintenanceController(MachineMaintenanceService maintenanceService) {
        this.maintenanceService = maintenanceService;
    }

    @GetMapping("/machine/{machineId}")
    public ResponseEntity<List<MachineMaintenanceEntity>> getAlertsByMachine(@PathVariable Integer machineId) {
        return ResponseEntity.ok(maintenanceService.getAlertsByMachine(machineId));
    }

    @GetMapping("/active")
    public ResponseEntity<List<MachineMaintenanceEntity>> getActiveAlerts() {
        return ResponseEntity.ok(maintenanceService.getActiveAlerts());
    }

    @GetMapping("/all")
    public ResponseEntity<List<MachineMaintenanceEntity>> getAllAlerts() {
        return ResponseEntity.ok(maintenanceService.getAllAlerts());
    }

    @PostMapping
    public ResponseEntity<MachineMaintenanceEntity> createAlert(@RequestBody MachineMaintenanceEntity entity) {
        if (entity.getMachineId() == null || entity.getIssueDescription() == null || entity.getIssueDescription().isBlank()) {
            return ResponseEntity.badRequest().build();
        }
        MachineMaintenanceEntity created = maintenanceService.createAlert(entity);
        return ResponseEntity.status(HttpStatus.CREATED).body(created);
    }

    @PutMapping("/{id}/resolve")
    public ResponseEntity<MachineMaintenanceEntity> resolveAlert(@PathVariable Integer id) {
        return maintenanceService.resolveAlert(id)
                .map(ResponseEntity::ok)
                .orElse(ResponseEntity.notFound().build());
    }

    @PutMapping("/{id}/status")
    public ResponseEntity<MachineMaintenanceEntity> updateStatus(@PathVariable Integer id, @RequestBody Map<String, String> body) {
        String status = body.get("status");
        if (status == null || status.isBlank()) {
            return ResponseEntity.badRequest().build();
        }
        return maintenanceService.updateStatus(id, status)
                .map(ResponseEntity::ok)
                .orElse(ResponseEntity.notFound().build());
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Void> deleteAlert(@PathVariable Integer id) {
        maintenanceService.deleteAlert(id);
        return ResponseEntity.noContent().build();
    }
}

