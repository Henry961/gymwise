package com.nigma.gymwise.GymWise.infrastructure.rest;

import com.nigma.gymwise.GymWise.application.ReportService;
import com.nigma.gymwise.GymWise.infrastructure.dto.report.ClassReportDTO;
import com.nigma.gymwise.GymWise.infrastructure.dto.report.FinancialReportDTO;
import com.nigma.gymwise.GymWise.infrastructure.dto.report.MembershipReportDTO;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDate;

@Tag(name = "Reports Management", description = "Endpoints for executive and operational reports")
@RestController
@RequestMapping("/api/reports")
@CrossOrigin(origins = "*")
@RequiredArgsConstructor
public class ReportController {

    private final ReportService reportService;

    @Operation(summary = "Get financial report by date range")
    @GetMapping("/financial")
    public ResponseEntity<FinancialReportDTO> getFinancialReport(
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate startDate,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate endDate) {
        return ResponseEntity.ok(reportService.getFinancialReport(startDate, endDate));
    }

    @Operation(summary = "Get memberships and renewals report by date range")
    @GetMapping("/memberships")
    public ResponseEntity<MembershipReportDTO> getMembershipReport(
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate startDate,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate endDate) {
        return ResponseEntity.ok(reportService.getMembershipReport(startDate, endDate));
    }

    @Operation(summary = "Get classes and attendance report by date range")
    @GetMapping("/classes")
    public ResponseEntity<ClassReportDTO> getClassReport(
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate startDate,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate endDate) {
        return ResponseEntity.ok(reportService.getClassReport(startDate, endDate));
    }

    @Operation(summary = "Get VIP trainers demand and hours report by date range")
    @GetMapping("/vip-trainers")
    public ResponseEntity<com.nigma.gymwise.GymWise.infrastructure.dto.report.VipTrainerReportDTO> getVipTrainerReport(
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate startDate,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate endDate) {
        return ResponseEntity.ok(reportService.getVipTrainerReport(startDate, endDate));
    }

    @Operation(summary = "Schedule a 1-hour VIP personal training session")
    @PostMapping("/vip-sessions")
    public ResponseEntity<com.nigma.gymwise.GymWise.infrastructure.dto.report.VipSessionDetailDTO> scheduleVipSession(
            @RequestBody com.nigma.gymwise.GymWise.infrastructure.dto.report.CreateVipSessionDTO dto) {
        return ResponseEntity.ok(reportService.scheduleVipSession(dto));
    }

    @Operation(summary = "Assign or change dedicated trainer for a VIP member")
    @PutMapping("/assign-trainer")
    public ResponseEntity<Boolean> assignTrainer(
            @RequestBody com.nigma.gymwise.GymWise.infrastructure.dto.report.AssignTrainerDTO dto) {
        return ResponseEntity.ok(reportService.assignTrainer(dto));
    }
}
