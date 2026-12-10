package com.nigma.gymwise.GymWise.application;

import com.nigma.gymwise.GymWise.domain.port.IExerciseMachineRepository;
import com.nigma.gymwise.GymWise.infrastructure.adapter.IMachineMaintenanceCrudRepository;
import com.nigma.gymwise.GymWise.infrastructure.entity.MachineMaintenanceEntity;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;
import java.util.Set;

@Service
public class MachineMaintenanceService {

    private static final Set<String> VALID_PRIORITIES = Set.of("HIGH", "MEDIUM", "LOW");
    private static final Set<String> VALID_STATUSES = Set.of("REPORTED", "IN_PROGRESS", "RESOLVED");

    private final IMachineMaintenanceCrudRepository maintenanceRepository;
    private final IExerciseMachineRepository machineRepository;

    public MachineMaintenanceService(IMachineMaintenanceCrudRepository maintenanceRepository,
                                     IExerciseMachineRepository machineRepository) {
        this.maintenanceRepository = maintenanceRepository;
        this.machineRepository = machineRepository;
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
        if (entity == null || entity.getMachineId() == null) {
            throw new IllegalArgumentException("El ID de la máquina es obligatorio.");
        }
        if (machineRepository.findById(entity.getMachineId()).isEmpty()) {
            throw new IllegalArgumentException("La máquina especificada (#" + entity.getMachineId() + ") no existe.");
        }
        if (entity.getIssueDescription() == null || entity.getIssueDescription().trim().length() < 3) {
            throw new IllegalArgumentException("La descripción de la falla debe tener al menos 3 caracteres.");
        }
        entity.setIssueDescription(entity.getIssueDescription().trim());

        if (entity.getReportedAt() == null) {
            entity.setReportedAt(LocalDateTime.now());
        }
        String normalizedStatus = (entity.getStatus() == null || entity.getStatus().isBlank())
                ? "REPORTED"
                : entity.getStatus().trim().toUpperCase();
        if (!VALID_STATUSES.contains(normalizedStatus)) {
            throw new IllegalArgumentException("Estado de mantenimiento inválido: " + entity.getStatus());
        }
        entity.setStatus(normalizedStatus);

        String normalizedPriority = (entity.getPriority() == null || entity.getPriority().isBlank())
                ? "MEDIUM"
                : entity.getPriority().trim().toUpperCase();
        if (!VALID_PRIORITIES.contains(normalizedPriority)) {
            throw new IllegalArgumentException("Prioridad inválida (usa HIGH, MEDIUM o LOW): " + entity.getPriority());
        }
        entity.setPriority(normalizedPriority);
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
        if (status == null || status.isBlank()) {
            throw new IllegalArgumentException("El estado es obligatorio.");
        }
        String normalizedStatus = status.trim().toUpperCase();
        if (!VALID_STATUSES.contains(normalizedStatus)) {
            throw new IllegalArgumentException("Estado de mantenimiento inválido: " + status);
        }
        return maintenanceRepository.findById(id).map(alert -> {
            alert.setStatus(normalizedStatus);
            if ("RESOLVED".equals(normalizedStatus)) {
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

