package com.nigma.gymwise.GymWise.application;

import com.nigma.gymwise.GymWise.infrastructure.adapter.IMachineMaintenanceCrudRepository;
import com.nigma.gymwise.GymWise.infrastructure.entity.MachineMaintenanceEntity;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

@Service
public class MachineMaintenanceService {

    private final IMachineMaintenanceCrudRepository maintenanceRepository;

    public MachineMaintenanceService(IMachineMaintenanceCrudRepository maintenanceRepository) {
        this.maintenanceRepository = maintenanceRepository;
    }

    @Transactional(readOnly = true)
    public List<MachineMaintenanceEntity> getAlertsByMachine(Integer machineId) {
        return maintenanceRepository.findByMachineIdOrderByReportedAtDesc(machineId);
    }

    @Transactional(readOnly = true)
    public List<MachineMaintenanceEntity> getActiveAlerts() {
        return maintenanceRepository.findByStatusNotOrderByReportedAtDesc("RESOLVED");
    }

    @Transactional(readOnly = true)
    public List<MachineMaintenanceEntity> getAllAlerts() {
        return maintenanceRepository.findAllByOrderByReportedAtDesc();
    }

    @Transactional(readOnly = true)
    public Optional<MachineMaintenanceEntity> getAlertById(Integer id) {
        return maintenanceRepository.findById(id);
    }

    @Transactional
    public MachineMaintenanceEntity createAlert(MachineMaintenanceEntity entity) {
        if (entity.getReportedAt() == null) {
            entity.setReportedAt(LocalDateTime.now());
        }
        if (entity.getStatus() == null || entity.getStatus().isBlank()) {
            entity.setStatus("REPORTED");
        }
        if (entity.getPriority() == null || entity.getPriority().isBlank()) {
            entity.setPriority("MEDIUM");
        }
        // Normalize priority to uppercase (HIGH, MEDIUM, LOW)
        entity.setPriority(entity.getPriority().toUpperCase());
        return maintenanceRepository.save(entity);
    }

    @Transactional
    public Optional<MachineMaintenanceEntity> resolveAlert(Integer id) {
        return maintenanceRepository.findById(id).map(alert -> {
            alert.setStatus("RESOLVED");
            alert.setResolvedAt(LocalDateTime.now());
            return maintenanceRepository.save(alert);
        });
    }

    @Transactional
    public Optional<MachineMaintenanceEntity> updateStatus(Integer id, String status) {
        return maintenanceRepository.findById(id).map(alert -> {
            alert.setStatus(status.toUpperCase());
            if ("RESOLVED".equalsIgnoreCase(status)) {
                alert.setResolvedAt(LocalDateTime.now());
            } else {
                alert.setResolvedAt(null);
            }
            return maintenanceRepository.save(alert);
        });
    }

    @Transactional
    public void deleteAlert(Integer id) {
        maintenanceRepository.deleteById(id);
    }
}

