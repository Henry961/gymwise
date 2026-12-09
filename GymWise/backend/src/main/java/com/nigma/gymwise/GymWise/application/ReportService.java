package com.nigma.gymwise.GymWise.application;

import com.nigma.gymwise.GymWise.infrastructure.adapter.*;
import com.nigma.gymwise.GymWise.infrastructure.dto.report.*;
import com.nigma.gymwise.GymWise.infrastructure.entity.UserMembershipEntity;
import com.nigma.gymwise.GymWise.infrastructure.entity.UserProfileEntity;
import com.nigma.gymwise.GymWise.infrastructure.entity.VipTrainingSessionEntity;
import com.nigma.gymwise.GymWise.infrastructure.entity.payment.PaymentTransactionEntity;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.sql.Date;
import java.sql.Timestamp;
import java.time.*;
import java.time.temporal.ChronoUnit;
import java.util.*;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class ReportService {

    private final IPaymentTransactionCrudRepository transactionRepo;
    private final IUserMembershipCrudRepository membershipRepo;
    private final IClassScheduleCrudRepository scheduleRepo;
    private final IMembershipTypeCrudRepository membershipTypeRepo;
    private final IUserCrudRepository userRepo;
    private final IVipTrainingSessionCrudRepository vipSessionRepo;

    @Transactional(readOnly = true)
    public FinancialReportDTO getFinancialReport(LocalDate startDate, LocalDate endDate) {
        LocalDate start = startDate != null ? startDate : LocalDate.now().withDayOfMonth(1);
        LocalDate end = endDate != null ? endDate : LocalDate.now();

        Instant startInstant = start.atStartOfDay(ZoneId.systemDefault()).toInstant();
        Instant endInstant = end.atTime(LocalTime.MAX).atZone(ZoneId.systemDefault()).toInstant();

        List<PaymentTransactionEntity> transactions = transactionRepo.findByCreatedAtBetweenOrderByCreatedAtDesc(startInstant, endInstant);

        Set<Integer> txUserIds = transactions.stream()
                .map(PaymentTransactionEntity::getUserId)
                .filter(Objects::nonNull)
                .collect(Collectors.toSet());

        Map<Integer, UserProfileEntity> userMap = new HashMap<>();
        if (!txUserIds.isEmpty()) {
            userRepo.findAllById(txUserIds).forEach(u -> userMap.put(u.getIdUser(), u));
        }

        Map<Integer, String> membershipTypeMap = new HashMap<>();
        membershipTypeRepo.findAll().forEach(m -> membershipTypeMap.put(m.getId(), m.getNameMembership()));

        BigDecimal totalRevenue = BigDecimal.ZERO;
        BigDecimal pendingAmount = BigDecimal.ZERO;
        long totalTransactions = transactions.size();
        long approvedCount = 0;
        long pendingCount = 0;

        List<FinancialReportItemDTO> items = new ArrayList<>();

        for (PaymentTransactionEntity tx : transactions) {
            BigDecimal amount = BigDecimal.valueOf(tx.getAmountInCents()).divide(BigDecimal.valueOf(100), 2, RoundingMode.HALF_UP);
            String status = tx.getStatus() != null ? tx.getStatus().name() : "PENDING";

            if ("APPROVED".equalsIgnoreCase(status)) {
                totalRevenue = totalRevenue.add(amount);
                approvedCount++;
            } else if ("PENDING".equalsIgnoreCase(status) || "PROCESSING".equalsIgnoreCase(status)) {
                pendingAmount = pendingAmount.add(amount);
                pendingCount++;
            }

            UserProfileEntity user = tx.getUserId() != null ? userMap.get(tx.getUserId()) : null;
            String customerName = user != null ? (user.getNameUser() + " " + user.getLastName()).trim() : "Cliente";
            String membershipName = tx.getMembershipId() != null ? membershipTypeMap.getOrDefault(tx.getMembershipId(), "Membresía") : "Membresía";

            items.add(FinancialReportItemDTO.builder()
                    .id(tx.getId())
                    .reference(tx.getReference())
                    .customerName(customerName)
                    .customerEmail(tx.getCustomerEmail() != null ? tx.getCustomerEmail() : (user != null ? user.getEmail() : ""))
                    .concept("Suscripción " + membershipName)
                    .paymentMethod(tx.getPaymentMethod() != null ? tx.getPaymentMethod().name() : (tx.getGateway() != null ? tx.getGateway().name() : "EFECTIVO"))
                    .gateway(tx.getGateway() != null ? tx.getGateway().name() : "MANUAL")
                    .amount(amount)
                    .currency(tx.getCurrency() != null ? tx.getCurrency() : "COP")
                    .status(status)
                    .date(LocalDateTime.ofInstant(tx.getCreatedAt(), ZoneId.systemDefault()))
                    .build());
        }

        BigDecimal averageTicket = approvedCount > 0
                ? totalRevenue.divide(BigDecimal.valueOf(approvedCount), 2, RoundingMode.HALF_UP)
                : BigDecimal.ZERO;

        return FinancialReportDTO.builder()
                .totalRevenue(totalRevenue)
                .totalTransactions(totalTransactions)
                .approvedTransactions(approvedCount)
                .pendingTransactions(pendingCount)
                .pendingAmount(pendingAmount)
                .averageTicket(averageTicket)
                .items(items)
                .build();
    }

    @Transactional(readOnly = true)
    public MembershipReportDTO getMembershipReport(LocalDate startDate, LocalDate endDate) {
        List<Object[]> rows = membershipRepo.findMembershipsDetailed();
        List<MembershipReportItemDTO> items = new ArrayList<>();

        long activeCount = 0;
        long expiringSoonCount = 0;
        long expiredCount = 0;
        LocalDate today = LocalDate.now();

        for (Object[] r : rows) {
            Integer id = r[0] != null ? ((Number) r[0]).intValue() : null;
            Integer userId = r[1] != null ? ((Number) r[1]).intValue() : null;
            String memberName = r[2] != null ? r[2].toString() : "Socio";
            String email = r[3] != null ? r[3].toString() : "";
            String phoneNumber = r[4] != null ? r[4].toString() : "";
            String document = r[5] != null ? r[5].toString() : "";
            String membershipName = r[6] != null ? r[6].toString() : "Sin plan";

            LocalDate expDate = null;
            if (r[7] instanceof Date) {
                expDate = ((Date) r[7]).toLocalDate();
            } else if (r[7] instanceof LocalDate) {
                expDate = (LocalDate) r[7];
            }

            Boolean active = r[8] != null ? (Boolean) r[8] : false;

            // Date range filter
            if (startDate != null && expDate != null && expDate.isBefore(startDate)) {
                continue;
            }
            if (endDate != null && expDate != null && expDate.isAfter(endDate)) {
                continue;
            }

            long daysRemaining = expDate != null ? ChronoUnit.DAYS.between(today, expDate) : -999;
            String status;

            if (expDate == null || !active) {
                status = "SIN_PLAN";
            } else if (daysRemaining < 0) {
                status = "VENCIDO";
                expiredCount++;
            } else if (daysRemaining <= 7) {
                status = "POR_VENCER";
                expiringSoonCount++;
                activeCount++;
            } else {
                status = "AL_DIA";
                activeCount++;
            }

            items.add(MembershipReportItemDTO.builder()
                    .id(id)
                    .userId(userId)
                    .memberName(memberName)
                    .email(email)
                    .phoneNumber(phoneNumber)
                    .document(document)
                    .membershipName(membershipName)
                    .expirationDate(expDate)
                    .daysRemaining(daysRemaining >= -900 ? daysRemaining : 0)
                    .status(status)
                    .build());
        }

        return MembershipReportDTO.builder()
                .totalEvaluated(items.size())
                .activeCount(activeCount)
                .expiringSoonCount(expiringSoonCount)
                .expiredCount(expiredCount)
                .items(items)
                .build();
    }

    @Transactional(readOnly = true)
    public ClassReportDTO getClassReport(LocalDate startDate, LocalDate endDate) {
        LocalDate start = startDate != null ? startDate : LocalDate.now().withDayOfMonth(1);
        LocalDate end = endDate != null ? endDate : LocalDate.now().plusMonths(1);

        LocalDateTime startDt = start.atStartOfDay();
        LocalDateTime endDt = end.atTime(LocalTime.MAX);

        List<Object[]> rows = scheduleRepo.findSchedulesWithAttendanceByDateRange(startDt, endDt);
        List<ClassReportItemDTO> items = new ArrayList<>();

        long totalEnrollments = 0;
        long totalAttendances = 0;
        long totalAbsences = 0;
        double sumOccupancy = 0;

        for (Object[] r : rows) {
            Integer scheduleId = ((Number) r[0]).intValue();
            String className = r[2] != null ? r[2].toString() : "Clase";
            String instructorName = r[4] != null ? r[4].toString() : "Instructor";

            LocalDateTime startTime = null;
            if (r[6] instanceof Timestamp) {
                startTime = ((Timestamp) r[6]).toLocalDateTime();
            } else if (r[6] instanceof LocalDateTime) {
                startTime = (LocalDateTime) r[6];
            }

            LocalDateTime endTime = null;
            if (r[7] instanceof Timestamp) {
                endTime = ((Timestamp) r[7]).toLocalDateTime();
            } else if (r[7] instanceof LocalDateTime) {
                endTime = (LocalDateTime) r[7];
            }

            String room = r[8] != null ? r[8].toString() : "Sala Principal";
            Integer maxCapacity = r[9] != null ? ((Number) r[9]).intValue() : 20;
            long enrolledCount = r[10] != null ? ((Number) r[10]).longValue() : 0;
            long attendedCount = r[11] != null ? ((Number) r[11]).longValue() : 0;
            long absentCount = r[12] != null ? ((Number) r[12]).longValue() : 0;

            double occupancyRate = maxCapacity > 0 ? (enrolledCount * 100.0) / maxCapacity : 0.0;
            occupancyRate = Math.round(occupancyRate * 10.0) / 10.0;

            totalEnrollments += enrolledCount;
            totalAttendances += attendedCount;
            totalAbsences += absentCount;
            sumOccupancy += occupancyRate;

            items.add(ClassReportItemDTO.builder()
                    .scheduleId(scheduleId)
                    .className(className)
                    .instructorName(instructorName)
                    .startTime(startTime)
                    .endTime(endTime)
                    .room(room)
                    .maxCapacity(maxCapacity)
                    .enrolledCount(enrolledCount)
                    .attendedCount(attendedCount)
                    .absentCount(absentCount)
                    .occupancyRate(occupancyRate)
                    .build());
        }

        double averageOccupancyPercent = !items.isEmpty()
                ? Math.round((sumOccupancy / items.size()) * 10.0) / 10.0
                : 0.0;

        return ClassReportDTO.builder()
                .totalSessions(items.size())
                .totalEnrollments(totalEnrollments)
                .totalAttendances(totalAttendances)
                .totalAbsences(totalAbsences)
                .averageOccupancyPercent(averageOccupancyPercent)
                .items(items)
                .build();
    }

    @Transactional(readOnly = true)
    public VipTrainerReportDTO getVipTrainerReport(LocalDate startDate, LocalDate endDate) {
        LocalDate start = startDate != null ? startDate : LocalDate.now().withDayOfMonth(1);
        LocalDate end = endDate != null ? endDate : LocalDate.now().withDayOfMonth(LocalDate.now().lengthOfMonth());

        // 1. Get all trainers (idRol = 2)
        List<UserProfileEntity> trainers = userRepo.findTrainers();
        Map<Integer, UserProfileEntity> trainerMap = new HashMap<>();
        for (UserProfileEntity t : trainers) {
            trainerMap.put(t.getIdUser(), t);
        }

        // 2. Preload membership types
        Map<Integer, String> membershipTypeMap = new HashMap<>();
        membershipTypeRepo.findAll().forEach(m -> membershipTypeMap.put(m.getId(), m.getNameMembership()));

        // 3. Get all VIP / Personalized memberships (type 2: Personalizado, type 3: VIP Anual)
        List<UserMembershipEntity> vipMemberships = membershipRepo.findByTypeMembershipIdIn(Arrays.asList(2, 3));
        Map<Integer, UserMembershipEntity> vipMembershipByUserMap = new HashMap<>();
        Set<Integer> requiredUserIds = new HashSet<>();

        for (UserMembershipEntity um : vipMemberships) {
            if (um.getUserId() != null) {
                vipMembershipByUserMap.putIfAbsent(um.getUserId(), um);
                requiredUserIds.add(um.getUserId());
            }
        }

        // 4. Get all VIP sessions in date range
        List<VipTrainingSessionEntity> sessions =
                vipSessionRepo.findBySessionDateBetweenOrderBySessionDateDescStartTimeAsc(start, end);
        for (VipTrainingSessionEntity s : sessions) {
            if (s.getUserId() != null) requiredUserIds.add(s.getUserId());
        }

        // 5. Load only required users in a single batch query
        Map<Integer, UserProfileEntity> userMap = new HashMap<>(trainerMap);
        if (!requiredUserIds.isEmpty()) {
            userRepo.findAllById(requiredUserIds).forEach(u -> userMap.put(u.getIdUser(), u));
        }

        long totalVipMembers = vipMemberships.size();
        long totalVipMembersWithTrainer = 0;
        Map<Integer, List<String>> trainerAssignedMembersMap = new HashMap<>();
        Map<Integer, Long> trainerAssignedCountMap = new HashMap<>();

        for (UserMembershipEntity um : vipMemberships) {
            if (um.getTrainerId() != null) {
                totalVipMembersWithTrainer++;
                trainerAssignedCountMap.put(um.getTrainerId(), trainerAssignedCountMap.getOrDefault(um.getTrainerId(), 0L) + 1);

                UserProfileEntity member = userMap.get(um.getUserId());
                String memberName = member != null ? (member.getNameUser() + " " + member.getLastName()).trim() : "Socio #" + um.getUserId();
                trainerAssignedMembersMap.computeIfAbsent(um.getTrainerId(), k -> new ArrayList<>()).add(memberName);
            }
        }

        Map<Integer, Long> completedSessionsByTrainer = new HashMap<>();
        Map<Integer, Long> scheduledSessionsByTrainer = new HashMap<>();
        Map<Integer, Long> totalHoursByTrainer = new HashMap<>();
        long totalCompletedSessions = 0;
        long totalScheduledSessions = 0;
        long totalDedicatedHours = 0;

        List<VipSessionDetailDTO> sessionDetails = new ArrayList<>();

        for (VipTrainingSessionEntity s : sessions) {
            long durationMinutes = Duration.between(s.getStartTime(), s.getEndTime()).toMinutes();
            if (durationMinutes <= 0) durationMinutes = 60;
            long durationHours = (durationMinutes + 59) / 60; // 1 hour per session

            String st = s.getStatus() != null ? s.getStatus().toUpperCase() : "COMPLETED";
            if ("COMPLETED".equals(st) || "ATTENDED".equals(st)) {
                completedSessionsByTrainer.put(s.getTrainerId(), completedSessionsByTrainer.getOrDefault(s.getTrainerId(), 0L) + 1);
                totalCompletedSessions++;
                totalDedicatedHours += durationHours;
                totalHoursByTrainer.put(s.getTrainerId(), totalHoursByTrainer.getOrDefault(s.getTrainerId(), 0L) + durationHours);
            } else if ("SCHEDULED".equals(st)) {
                scheduledSessionsByTrainer.put(s.getTrainerId(), scheduledSessionsByTrainer.getOrDefault(s.getTrainerId(), 0L) + 1);
                totalScheduledSessions++;
                totalDedicatedHours += durationHours;
                totalHoursByTrainer.put(s.getTrainerId(), totalHoursByTrainer.getOrDefault(s.getTrainerId(), 0L) + durationHours);
            }

            UserProfileEntity client = userMap.get(s.getUserId());
            UserProfileEntity trainer = trainerMap.get(s.getTrainerId());

            UserMembershipEntity mbs = vipMembershipByUserMap.get(s.getUserId());
            String mbsName = (mbs != null && mbs.getTypeMembershipId() != null)
                    ? membershipTypeMap.getOrDefault(mbs.getTypeMembershipId(), "VIP")
                    : "VIP";

            sessionDetails.add(VipSessionDetailDTO.builder()
                    .sessionId(s.getId())
                    .memberId(s.getUserId())
                    .memberName(client != null ? (client.getNameUser() + " " + client.getLastName()).trim() : "Socio #" + s.getUserId())
                    .memberEmail(client != null ? client.getEmail() : "")
                    .membershipName(mbsName)
                    .trainerId(s.getTrainerId())
                    .trainerName(trainer != null ? (trainer.getNameUser() + " " + trainer.getLastName()).trim() : "Entrenador #" + s.getTrainerId())
                    .sessionDate(s.getSessionDate())
                    .startTime(s.getStartTime())
                    .endTime(s.getEndTime())
                    .durationMinutes((int) durationMinutes)
                    .status(st)
                    .notes(s.getNotes() != null ? s.getNotes() : "Sesión Personalizada (1 Hora)")
                    .build());
        }

        // 6. Build trainer ranking items
        List<VipTrainerReportItemDTO> trainerItems = new ArrayList<>();
        String topTrainerName = "Sin datos";
        Integer topTrainerId = null;
        String topTrainerPhoto = null;
        long topTrainerHours = 0;
        long maxScore = -1;

        for (UserProfileEntity t : trainers) {
            int tid = t.getIdUser();
            long assignedMembers = trainerAssignedCountMap.getOrDefault(tid, 0L);
            long completed = completedSessionsByTrainer.getOrDefault(tid, 0L);
            long scheduled = scheduledSessionsByTrainer.getOrDefault(tid, 0L);
            long hours = totalHoursByTrainer.getOrDefault(tid, (completed + scheduled));

            double demandShare = totalVipMembersWithTrainer > 0
                    ? Math.round((assignedMembers * 100.0 / totalVipMembersWithTrainer) * 10.0) / 10.0
                    : 0.0;

            String workloadStatus;
            if (assignedMembers >= 3 || hours >= 8) {
                workloadStatus = "ALTA_DEMANDA";
            } else if (assignedMembers >= 1 || hours >= 3) {
                workloadStatus = "MODERADA";
            } else {
                workloadStatus = "DISPONIBLE";
            }

            VipTrainerReportItemDTO item = VipTrainerReportItemDTO.builder()
                    .trainerId(tid)
                    .trainerName((t.getNameUser() + " " + t.getLastName()).trim())
                    .email(t.getEmail())
                    .phoneNumber(t.getPhoneNumber())
                    .photoUrl(t.getUrlImg())
                    .assignedVipMembersCount(assignedMembers)
                    .completedSessionsCount(completed)
                    .scheduledSessionsCount(scheduled)
                    .totalHoursDedicated(hours)
                    .demandSharePercent(demandShare)
                    .assignedMemberNames(trainerAssignedMembersMap.getOrDefault(tid, Collections.emptyList()))
                    .workloadStatus(workloadStatus)
                    .build();

            trainerItems.add(item);

            long score = (assignedMembers * 100) + hours;
            if (score > maxScore) {
                maxScore = score;
                topTrainerName = item.getTrainerName();
                topTrainerId = tid;
                topTrainerPhoto = t.getUrlImg();
                topTrainerHours = hours;
            }
        }

        trainerItems.sort((a, b) -> {
            int cmp = Long.compare(b.getAssignedVipMembersCount(), a.getAssignedVipMembersCount());
            if (cmp != 0) return cmp;
            return Long.compare(b.getTotalHoursDedicated(), a.getTotalHoursDedicated());
        });

        double coverageRate = totalVipMembers > 0
                ? Math.round((totalVipMembersWithTrainer * 100.0 / totalVipMembers) * 10.0) / 10.0
                : 0.0;

        return VipTrainerReportDTO.builder()
                .topTrainerName(topTrainerName)
                .topTrainerId(topTrainerId)
                .topTrainerPhoto(topTrainerPhoto)
                .topTrainerHours(topTrainerHours)
                .totalVipMembersWithTrainer(totalVipMembersWithTrainer)
                .totalDedicatedHours(totalDedicatedHours)
                .totalCompletedSessions(totalCompletedSessions)
                .totalScheduledSessions(totalScheduledSessions)
                .assignmentCoverageRate(coverageRate)
                .trainers(trainerItems)
                .recentSessions(sessionDetails)
                .build();
    }

    @Transactional
    public VipSessionDetailDTO scheduleVipSession(CreateVipSessionDTO dto) {
        if (dto.getUserId() == null || dto.getTrainerId() == null || dto.getSessionDate() == null || dto.getStartTime() == null) {
            throw new IllegalArgumentException("Todos los campos (socio, entrenador, fecha y hora de inicio) son obligatorios.");
        }

        LocalTime start = dto.getStartTime();
        LocalTime end = start.plusHours(1); // exactly 1 hour duration!

        VipTrainingSessionEntity session = VipTrainingSessionEntity.builder()
                .userId(dto.getUserId())
                .trainerId(dto.getTrainerId())
                .sessionDate(dto.getSessionDate())
                .startTime(start)
                .endTime(end)
                .status("SCHEDULED")
                .notes(dto.getNotes() != null && !dto.getNotes().trim().isEmpty() ? dto.getNotes().trim() : "Sesión Personalizada VIP (1 Hora)")
                .createdAt(LocalDateTime.now())
                .build();

        VipTrainingSessionEntity saved = vipSessionRepo.save(session);

        membershipRepo.findByUserId(dto.getUserId()).ifPresent(mbs -> {
            mbs.setTrainerId(dto.getTrainerId());
            membershipRepo.save(mbs);
        });

        UserProfileEntity client = userRepo.findById(dto.getUserId()).orElse(null);
        UserProfileEntity trainer = userRepo.findById(dto.getTrainerId()).orElse(null);

        return VipSessionDetailDTO.builder()
                .sessionId(saved.getId())
                .memberId(saved.getUserId())
                .memberName(client != null ? (client.getNameUser() + " " + client.getLastName()).trim() : "Socio #" + saved.getUserId())
                .memberEmail(client != null ? client.getEmail() : "")
                .membershipName("VIP / Personalizado")
                .trainerId(saved.getTrainerId())
                .trainerName(trainer != null ? (trainer.getNameUser() + " " + trainer.getLastName()).trim() : "Entrenador #" + saved.getTrainerId())
                .sessionDate(saved.getSessionDate())
                .startTime(saved.getStartTime())
                .endTime(saved.getEndTime())
                .durationMinutes(60)
                .status(saved.getStatus())
                .notes(saved.getNotes())
                .build();
    }

    @Transactional
    public boolean assignTrainer(AssignTrainerDTO dto) {
        UserMembershipEntity mbs = membershipRepo.findByUserId(dto.getUserId())
                .orElseThrow(() -> new IllegalArgumentException("El socio no cuenta con membresía registrada."));
        mbs.setTrainerId(dto.getTrainerId());
        membershipRepo.save(mbs);
        return true;
    }
}
