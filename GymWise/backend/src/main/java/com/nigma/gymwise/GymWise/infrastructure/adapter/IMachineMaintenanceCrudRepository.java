package com.nigma.gymwise.GymWise.infrastructure.adapter;

import com.nigma.gymwise.GymWise.infrastructure.entity.MachineMaintenanceEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface IMachineMaintenanceCrudRepository extends JpaRepository<MachineMaintenanceEntity, Integer> {

    List<MachineMaintenanceEntity> findByMachineIdOrderByReportedAtDesc(Integer machineId);

    List<MachineMaintenanceEntity> findByStatusNotOrderByReportedAtDesc(String status);

    List<MachineMaintenanceEntity> findAllByOrderByReportedAtDesc();

    @Query(value = "SELECT mm.pk_id_maintenance, em.em_name, mm.issue_description, mm.priority, mm.status, mm.reported_at " +
            "FROM machine_maintenance mm " +
            "LEFT JOIN exercise_machine em ON mm.fk_id_mch = em.pk_id_mch " +
            "WHERE mm.status != 'RESOLVED' " +
            "ORDER BY mm.reported_at DESC LIMIT 5", nativeQuery = true)
    List<Object[]> findActiveAlertsWithMachineName();
}
