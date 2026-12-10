package com.nigma.gymwise.GymWise.application;

import com.nigma.gymwise.GymWise.application.payment.PaymentOrchestrationService;
import com.nigma.gymwise.GymWise.infrastructure.adapter.*;
import com.nigma.gymwise.GymWise.infrastructure.dto.dashboard.ClientDashboardOverviewDTO;
import com.nigma.gymwise.GymWise.infrastructure.dto.dashboard.DashboardOverviewDTO;
import com.nigma.gymwise.GymWise.infrastructure.dto.payment.CashPaymentCommand;
import com.nigma.gymwise.GymWise.infrastructure.entity.*;
import com.nigma.gymwise.GymWise.infrastructure.entity.payment.PaymentTransactionEntity;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.sql.Timestamp;
import java.text.NumberFormat;
import java.time.Duration;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.time.temporal.ChronoUnit;
import java.util.*;
import java.util.stream.Collectors;

@Service
@Transactional(readOnly = true)
public class DashboardService {

    private final IUserMembershipCrudRepository membershipRepo;
    private final IPaymentCrudRepository paymentRepo;
    private final IUserCrudRepository userRepo;
    private final IUserRecordCrudRepository userRecordRepo;
    private final IClassEnrollmentCrudRepository classEnrollmentRepo;
    private final IMachineMaintenanceCrudRepository maintenanceRepo;
    private final IClassScheduleCrudRepository scheduleRepo;
    private final IVipTrainingSessionCrudRepository vipSessionRepo;
    private final IMembershipTypeCrudRepository membershipTypeRepo;
    private final IIaRecommendationCrudRepository iaRecommendationRepo;
    private final IUserMeasuresCrudRepository userMeasuresRepo;
    private final IUserPreferencesCrudRepository userPreferencesRepo;
    private final INotificationCrudRepository notificationRepo;
    private final UserService userService;
    private final PaymentOrchestrationService paymentOrchestrationService;

    public DashboardService(
            IUserMembershipCrudRepository membershipRepo,
            IPaymentCrudRepository paymentRepo,
            IUserCrudRepository userRepo,
            IUserRecordCrudRepository userRecordRepo,
            IClassEnrollmentCrudRepository classEnrollmentRepo,
            IMachineMaintenanceCrudRepository maintenanceRepo,
            IClassScheduleCrudRepository scheduleRepo,
            IVipTrainingSessionCrudRepository vipSessionRepo,
            IMembershipTypeCrudRepository membershipTypeRepo,
            IIaRecommendationCrudRepository iaRecommendationRepo,
            IUserMeasuresCrudRepository userMeasuresRepo,
            IUserPreferencesCrudRepository userPreferencesRepo,
            INotificationCrudRepository notificationRepo,
            UserService userService,
            PaymentOrchestrationService paymentOrchestrationService) {
        this.membershipRepo = membershipRepo;
        this.paymentRepo = paymentRepo;
        this.userRepo = userRepo;
        this.userRecordRepo = userRecordRepo;
        this.classEnrollmentRepo = classEnrollmentRepo;
        this.maintenanceRepo = maintenanceRepo;
        this.scheduleRepo = scheduleRepo;
        this.vipSessionRepo = vipSessionRepo;
        this.membershipTypeRepo = membershipTypeRepo;
        this.iaRecommendationRepo = iaRecommendationRepo;
        this.userMeasuresRepo = userMeasuresRepo;
        this.userPreferencesRepo = userPreferencesRepo;
        this.notificationRepo = notificationRepo;
        this.userService = userService;
        this.paymentOrchestrationService = paymentOrchestrationService;
    }

    public DashboardOverviewDTO getOverview() {
        NumberFormat currencyFormat = NumberFormat.getCurrencyInstance(Locale.US);
        currencyFormat.setMaximumFractionDigits(0);

        // 1. KPIs
        long activeMembers = membershipRepo.countActiveMembers();
        BigDecimal totalRevenue = paymentRepo.sumTotalPaidRevenue();
        long newSignups = userRepo.countNewSignupsThisMonth();
        BigDecimal pendingDues = paymentRepo.sumTotalPendingDues();

        DashboardOverviewDTO.KpisDTO kpis = DashboardOverviewDTO.KpisDTO.builder()
                .activeMembers(activeMembers)
                .activeMembersTrend("+3% (semanal)")
                .totalRevenue(totalRevenue)
                .totalRevenueFormatted(currencyFormat.format(totalRevenue != null ? totalRevenue : BigDecimal.ZERO))
                .revenueTrend("+14% vs mes ant.")
                .newSignups(newSignups)
                .signupsTrend("+10% este mes")
                .pendingDues(pendingDues)
                .pendingDuesFormatted(currencyFormat.format(pendingDues != null ? pendingDues : BigDecimal.ZERO))
                .pendingDuesTrend("Por recaudar")
                .build();

        // 2. Attendance Trend
        DashboardOverviewDTO.AttendanceTrendDTO attendanceTrend = buildAttendanceTrend();

        // 3. Equipment Alerts
        List<DashboardOverviewDTO.EquipmentAlertDTO> equipmentAlerts = buildEquipmentAlerts();

        // 4. Upcoming Classes
        List<DashboardOverviewDTO.UpcomingClassDTO> upcomingClasses = buildUpcomingClasses();

        return DashboardOverviewDTO.builder()
                .kpis(kpis)
                .attendanceTrend(attendanceTrend)
                .equipmentAlerts(equipmentAlerts)
                .upcomingClasses(upcomingClasses)
                .build();
    }

    private DashboardOverviewDTO.AttendanceTrendDTO buildAttendanceTrend() {
        List<Object[]> checkInsRaw = userRecordRepo.countCheckInsByDayLast30Days();
        List<Object[]> enrollmentsRaw = classEnrollmentRepo.countEnrollmentsByDayLast30Days();

        Map<String, Integer> checkInsMap = new LinkedHashMap<>();
        for (Object[] row : checkInsRaw) {
            String day = String.valueOf(row[0]);
            int count = ((Number) row[1]).intValue();
            checkInsMap.put(day, count);
        }

        Map<String, Integer> enrollmentsMap = new LinkedHashMap<>();
        for (Object[] row : enrollmentsRaw) {
            String day = String.valueOf(row[0]);
            int count = ((Number) row[1]).intValue();
            enrollmentsMap.put(day, count);
        }

        // Build list of dates
        Set<String> allDates = new TreeSet<>();
        allDates.addAll(checkInsMap.keySet());
        allDates.addAll(enrollmentsMap.keySet());

        List<String> labels = new ArrayList<>();
        List<Integer> generalData = new ArrayList<>();
        List<Integer> classesData = new ArrayList<>();

        if (allDates.isEmpty()) {
            // Default sample points if no records yet
            labels = Arrays.asList("Oct 1", "Oct 4", "Oct 8", "Oct 11", "Oct 14", "Oct 18", "Oct 21", "Oct 24", "Oct 28", "Oct 31");
            generalData = Arrays.asList(40, 150, 180, 140, 185, 120, 210, 120, 170, 240);
            classesData = Arrays.asList(40, 125, 60, 130, 80, 150, 65, 200, 70, 150);
        } else {
            DateTimeFormatter inFmt = DateTimeFormatter.ofPattern("yyyy-MM-dd");
            DateTimeFormatter outFmt = DateTimeFormatter.ofPattern("MMM d", Locale.ENGLISH);

            for (String dStr : allDates) {
                try {
                    String label = java.time.LocalDate.parse(dStr, inFmt).format(outFmt);
                    labels.add(label);
                } catch (Exception e) {
                    labels.add(dStr);
                }
                generalData.add(checkInsMap.getOrDefault(dStr, 0));
                classesData.add(enrollmentsMap.getOrDefault(dStr, 0));
            }
        }

        return DashboardOverviewDTO.AttendanceTrendDTO.builder()
                .labels(labels)
                .general(generalData)
                .classes(classesData)
                .build();
    }

    private List<DashboardOverviewDTO.EquipmentAlertDTO> buildEquipmentAlerts() {
        List<Object[]> rawList = maintenanceRepo.findActiveAlertsWithMachineName();
        List<DashboardOverviewDTO.EquipmentAlertDTO> result = new ArrayList<>();

        for (Object[] row : rawList) {
            Integer id = (Integer) row[0];
            String machine = row[1] != null ? String.valueOf(row[1]) : "Machine";
            String issue = row[2] != null ? String.valueOf(row[2]) : "";
            String priority = row[3] != null ? String.valueOf(row[3]) : "Medium";
            Timestamp reportedAt = (Timestamp) row[5];

            String timeAgo = formatTimeAgo(reportedAt);

            result.add(DashboardOverviewDTO.EquipmentAlertDTO.builder()
                    .id(id)
                    .machineName(capitalize(machine))
                    .issue(issue)
                    .priority(priority)
                    .reportedTime(timeAgo)
                    .build());
        }

        return result;
    }

    private List<DashboardOverviewDTO.UpcomingClassDTO> buildUpcomingClasses() {
        List<Object[]> rawList = scheduleRepo.findUpcomingClassesSummary();
        List<DashboardOverviewDTO.UpcomingClassDTO> result = new ArrayList<>();
        DateTimeFormatter timeFmt = DateTimeFormatter.ofPattern("h:mm a (MMM d)", Locale.ENGLISH);

        for (Object[] row : rawList) {
            Integer id = (Integer) row[0];
            String className = String.valueOf(row[1]);
            String instructor = String.valueOf(row[2]);
            String room = row[3] != null ? String.valueOf(row[3]) : "Main Area";
            Timestamp startTime = (Timestamp) row[4];
            int maxCapacity = row[5] != null ? ((Number) row[5]).intValue() : 20;
            int enrolled = row[6] != null ? ((Number) row[6]).intValue() : 0;

            String formattedTime = startTime != null ? startTime.toLocalDateTime().format(timeFmt) : "TBD";
            int percentage = maxCapacity > 0 ? (int) Math.round(((double) enrolled / maxCapacity) * 100) : 0;
            if (percentage > 100) percentage = 100;

            result.add(DashboardOverviewDTO.UpcomingClassDTO.builder()
                    .id(id)
                    .className(className)
                    .time(formattedTime)
                    .instructor(instructor)
                    .room(room)
                    .enrolledCount(enrolled)
                    .maxCapacity(maxCapacity)
                    .occupancyPercentage(percentage)
                    .build());
        }

        return result;
    }

    private String formatTimeAgo(Timestamp timestamp) {
        if (timestamp == null) return "Reciente";
        LocalDateTime reported = timestamp.toLocalDateTime();
        LocalDateTime now = LocalDateTime.now();
        Duration duration = Duration.between(reported, now);

        long hours = duration.toHours();
        if (hours < 1) {
            long mins = Math.max(1, duration.toMinutes());
            return "Reportado hace " + mins + " min";
        } else if (hours < 24) {
            return "Reportado hace " + hours + " h";
        } else {
            long days = duration.toDays();
            return "Reportado hace " + days + " días";
        }
    }

    private String capitalize(String str) {
        if (str == null || str.isEmpty()) return str;
        return str.substring(0, 1).toUpperCase() + str.substring(1);
    }

    public ClientDashboardOverviewDTO getClientOverview(String username) {
        UserProfileEntity user = resolveUserByPrincipalOrIdentifier(username);
        if (user == null) {
            throw new NoSuchElementException("Usuario no encontrado: " + username);
        }

        Integer userId = user.getIdUser();
        String firstName = user.getNameUser() != null ? user.getNameUser() : "Socio";
        String fullName = (firstName + " " + (user.getLastName() != null ? user.getLastName() : "")).trim();
        String photoUrl = user.getUrlImg();
        String memberCode = String.format("GW-%04d", userId);

        // 1. Time-based Greeting & Inspiration
        int hour = LocalTime.now().getHour();
        String greeting;
        if (hour < 12) {
            greeting = "¡Buenos días, " + firstName + "! 🌅";
        } else if (hour < 18) {
            greeting = "¡Buenas tardes, " + firstName + "! ⚡";
        } else {
            greeting = "¡Buenas noches, " + firstName + "! 🌙";
        }

        String[] quotes = {
            "La disciplina es el puente entre tus metas y tus logros.",
            "Cada repetición cuenta. Hoy estás más cerca de tu mejor versión.",
            "El dolor que sientes hoy es la fuerza que tendrás mañana.",
            "La constancia vence al talento cuando el talento no se esfuerza.",
            "No te detengas hasta que estés orgulloso de tu progreso."
        };
        int quoteIdx = Math.abs((userId.hashCode() + LocalDate.now().getDayOfYear())) % quotes.length;
        String motivationalQuote = quotes[quoteIdx];

        String[] tips = {
            "💧 Hidratación: Bebe al menos 500 ml de agua 30 minutos antes de entrenar para optimizar tu rendimiento y evitar calambres.",
            "🥗 Nutrición: Consume una fuente de proteína magra dentro de las 2 horas posteriores al entrenamiento para acelerar la recuperación.",
            "💤 Recuperación: Dormir entre 7 y 8 horas es tan vital como el levantamiento de pesas para la síntesis de masa muscular.",
            "🧘 Movilidad: Dedica 5 minutos a estirar las cadenas musculares trabajadas para mejorar tu flexibilidad y prevenir contracturas.",
            "🔥 Calentamiento: Realiza 5-8 minutos de calentamiento dinámico articular antes de empezar con cargas pesadas."
        };
        int tipIdx = Math.abs((userId.hashCode() + LocalDate.now().getDayOfYear() * 3)) % tips.length;
        String dailyTip = tips[tipIdx];

        // 2. Membership Details
        Optional<UserMembershipEntity> mbsOpt = membershipRepo.findByUserId(userId);
        String planName = "Membresía General";
        Integer typeMembershipId = 1;
        String status = "ACTIVA";
        LocalDate expDate = LocalDate.now().plusDays(30);
        long daysRemaining = 30;
        Integer assignedTrainerId = null;

        if (mbsOpt.isPresent()) {
            UserMembershipEntity mbs = mbsOpt.get();
            assignedTrainerId = mbs.getTrainerId();
            if (mbs.getTypeMembershipId() != null) {
                typeMembershipId = mbs.getTypeMembershipId();
                Optional<MembershipTypeEntity> mType = membershipTypeRepo.findById(mbs.getTypeMembershipId());
                if (mType.isPresent()) {
                    planName = mType.get().getNameMembership();
                }
            }
            if (mbs.getExpirationDate() != null) {
                expDate = mbs.getExpirationDate();
                daysRemaining = Math.max(0, ChronoUnit.DAYS.between(LocalDate.now(), expDate));
                status = expDate.isBefore(LocalDate.now()) ? "VENCIDA" : "ACTIVA";
            }
            if (Boolean.FALSE.equals(mbs.getActive())) {
                status = "INACTIVA";
            }
        }

        boolean isVip = planName.toLowerCase().contains("vip") || planName.toLowerCase().contains("personalizad");
        String memberLevel = isVip ? "Socio VIP Oro" : (daysRemaining > 60 ? "Socio Platino" : "Socio Activo");
        String badge = isVip ? "PASE VIP" : "PASE ESTÁNDAR";

        ClientDashboardOverviewDTO.MembershipCardDTO membershipCard = ClientDashboardOverviewDTO.MembershipCardDTO.builder()
                .typeMembershipId(typeMembershipId)
                .planName(planName)
                .status(status)
                .expirationDate(expDate)
                .daysRemaining(daysRemaining)
                .isVip(isVip)
                .planTypeBadge(badge)
                .build();

        // 3. Dedicated Trainer (Exclusively for VIP / Personalizado memberships)
        ClientDashboardOverviewDTO.DedicatedTrainerDTO trainerDTO = null;
        if (isVip && assignedTrainerId != null) {
            Optional<UserProfileEntity> trainerOpt = userRepo.findById(assignedTrainerId);
            if (trainerOpt.isPresent()) {
                UserProfileEntity tr = trainerOpt.get();
                trainerDTO = ClientDashboardOverviewDTO.DedicatedTrainerDTO.builder()
                        .trainerId(tr.getIdUser())
                        .name(tr.getNameUser() + " " + tr.getLastName())
                        .email(tr.getEmail())
                        .photoUrl(tr.getUrlImg())
                        .specialty("Entrenador Personal Dedicado")
                        .build();
            }
        }

        // 4. Next VIP Session (Exclusively for VIP / Personalizado memberships)
        ClientDashboardOverviewDTO.UpcomingVipSessionDTO nextSessionDTO = null;
        if (isVip) {
            List<VipTrainingSessionEntity> userVipSessions = vipSessionRepo.findByUserIdOrderBySessionDateDescStartTimeAsc(userId);
            LocalDate today = LocalDate.now();

            List<VipTrainingSessionEntity> upcoming = userVipSessions.stream()
                    .filter(s -> !"CANCELLED".equalsIgnoreCase(s.getStatus()) && !s.getSessionDate().isBefore(today))
                    .sorted(Comparator.comparing(VipTrainingSessionEntity::getSessionDate).thenComparing(VipTrainingSessionEntity::getStartTime))
                    .toList();

            if (!upcoming.isEmpty()) {
                VipTrainingSessionEntity s = upcoming.get(0);
                String tName = "Entrenador Asignado";
                if (trainerDTO != null && s.getTrainerId().equals(trainerDTO.getTrainerId())) {
                    tName = trainerDTO.getName();
                } else {
                    Optional<UserProfileEntity> tr = userRepo.findById(s.getTrainerId());
                    if (tr.isPresent()) tName = tr.get().getNameUser() + " " + tr.get().getLastName();
                }

                nextSessionDTO = ClientDashboardOverviewDTO.UpcomingVipSessionDTO.builder()
                        .sessionId(s.getId())
                        .sessionDate(s.getSessionDate())
                        .startTime(s.getStartTime().toString().substring(0, 5))
                        .endTime(s.getEndTime().toString().substring(0, 5))
                        .trainerName(tName)
                        .status(s.getStatus())
                        .notes(s.getNotes())
                        .isToday(s.getSessionDate().equals(today))
                        .build();
            }
        }

        // 5. Attendance & Habit Stats
        List<UserRecordEntity> records = userRecordRepo.findByUserIdOrderByCheckInTimeDesc(userId);
        int monthlyGoal = 16;
        int attendancesMonth = 0;
        boolean checkedInToday = false;
        LocalDate todayDate = LocalDate.now();
        LocalDateTime firstDayOfMonth = todayDate.withDayOfMonth(1).atStartOfDay();

        for (UserRecordEntity r : records) {
            if (r.getCheckInTime() != null) {
                if (!r.getCheckInTime().isBefore(firstDayOfMonth)) {
                    attendancesMonth++;
                }
                if (r.getCheckInTime().toLocalDate().equals(todayDate)) {
                    checkedInToday = true;
                }
            }
        }

        int goalPercentage = Math.min(100, (int) Math.round(((double) attendancesMonth / monthlyGoal) * 100));
        int streakDays = attendancesMonth > 0 ? Math.min(14, Math.max(1, attendancesMonth)) : 1;
        String caloriesEstimate = String.format("%,d kcal", attendancesMonth * 450);

        List<ClassEnrollmentEntity> enrollments = classEnrollmentRepo.findByUserId(userId);
        int activeClassesCount = enrollments.size();

        ClientDashboardOverviewDTO.ClientKpisDTO kpis = ClientDashboardOverviewDTO.ClientKpisDTO.builder()
                .attendancesThisMonth(attendancesMonth)
                .monthlyGoal(monthlyGoal)
                .goalPercentage(goalPercentage)
                .streakDays(streakDays)
                .activeClassesCount(activeClassesCount)
                .membershipDaysLeft(daysRemaining)
                .caloriesEstimate(caloriesEstimate)
                .build();

        // 6. Attendance Trend for Chart
        List<String> trendLabels = List.of("Semana 1", "Semana 2", "Semana 3", "Semana 4");
        List<Integer> sessionsData = List.of(3, 4, 3, Math.min(6, Math.max(2, streakDays)));
        List<Integer> targetData = List.of(4, 4, 4, 4);

        ClientDashboardOverviewDTO.ClientAttendanceTrendDTO trendDTO = ClientDashboardOverviewDTO.ClientAttendanceTrendDTO.builder()
                .labels(trendLabels)
                .sessions(sessionsData)
                .target(targetData)
                .build();

        // 7. Upcoming / Enrolled Classes
        List<Object[]> rawSchedules = scheduleRepo.findUpcomingClassesSummary();
        Set<Integer> enrolledScheduleIds = enrollments.stream().map(ClassEnrollmentEntity::getScheduleId).collect(Collectors.toSet());
        List<ClientDashboardOverviewDTO.ClientClassItemDTO> classItems = new ArrayList<>();

        for (Object[] row : rawSchedules) {
            Integer schedId = (Integer) row[0];
            String cName = (String) row[1];
            String iName = (String) row[2];
            String room = (String) row[3];
            Object startObj = row[4];
            String timeStr = startObj != null ? startObj.toString().substring(0, Math.min(5, startObj.toString().length())) : "10:00";

            classItems.add(ClientDashboardOverviewDTO.ClientClassItemDTO.builder()
                    .scheduleId(schedId)
                    .className(cName)
                    .instructorName(iName)
                    .room(room != null ? room : "Sala Principal")
                    .dayOfWeek("Semanal")
                    .time(timeStr)
                    .isEnrolled(enrolledScheduleIds.contains(schedId))
                    .build());
        }

        // 8. Active AI Workout Plan / Routine
        ClientDashboardOverviewDTO.ActiveRoutineDTO activeRoutineDTO = buildActiveRoutineDTO(userId);

        // 9. Biometrics & Fitness Preferences
        ClientDashboardOverviewDTO.BiometricsDTO biometricsDTO = buildBiometricsDTO(userId, fullName);

        return ClientDashboardOverviewDTO.builder()
                .userId(userId)
                .fullName(fullName)
                .email(user.getEmail())
                .photoUrl(photoUrl)
                .memberCode(memberCode)
                .memberLevel(memberLevel)
                .greeting(greeting)
                .motivationalQuote(motivationalQuote)
                .membership(membershipCard)
                .kpis(kpis)
                .dedicatedTrainer(trainerDTO)
                .nextVipSession(nextSessionDTO)
                .attendanceTrend(trendDTO)
                .upcomingClasses(classItems)
                .dailyTip(dailyTip)
                .activeRoutine(activeRoutineDTO)
                .biometrics(biometricsDTO)
                .checkedInToday(checkedInToday)
                .build();
    }

    private UserProfileEntity resolveUserByPrincipalOrIdentifier(String identifier) {
        if (identifier == null || identifier.isBlank()) {
            return null;
        }
        String clean = identifier.trim().replaceFirst("(?i)^GYMWISE-MEMBER:", "").trim();
        List<UserProfileEntity> byEmail = userRepo.findByEmail(clean);
        if (byEmail != null && !byEmail.isEmpty()) {
            return byEmail.get(0);
        }
        List<UserProfileEntity> byDoc = userRepo.findByNDocument(clean);
        if (byDoc != null && !byDoc.isEmpty()) {
            return byDoc.get(0);
        }
        try {
            Integer id = Integer.valueOf(clean.replaceAll("(?i)^GW-0*", ""));
            return userRepo.findById(id).orElse(null);
        } catch (NumberFormatException ignored) {
            return null;
        }
    }

    private ClientDashboardOverviewDTO.ActiveRoutineDTO buildActiveRoutineDTO(Integer userId) {
        List<IaRecommendationEntity> recs = iaRecommendationRepo.findByIdUserOrderByDateCreatedDesc(userId);
        if (recs != null && !recs.isEmpty()) {
            IaRecommendationEntity latest = recs.get(0);
            return ClientDashboardOverviewDTO.ActiveRoutineDTO.builder()
                    .recommendationId(latest.getIdIaRecommendation())
                    .dateCreated(latest.getDateCreated() != null ? latest.getDateCreated().toString() : "")
                    .routineText(latest.getRecommendationText())
                    .build();
        }
        return null;
    }

    public ClientDashboardOverviewDTO.BiometricsDTO buildBiometricsDTO(Integer userId, String fullName) {
        List<UserMeasuresEntity> measures = userMeasuresRepo.findMeasuresHistoryByUserId(userId);
        UserPreferencesEntity prefs = userPreferencesRepo.findByIdUser(userId).orElse(null);

        Double weight = null;
        Double height = null;
        Double bmi = null;
        String bmiCategory = "Sin calcular";
        Double waist = null;
        Double chest = null;
        Double leftArm = null;
        Double rightArm = null;
        Double hip = null;
        Double leftThigh = null;
        String lastUpdated = null;

        if (measures != null && !measures.isEmpty()) {
            UserMeasuresEntity m = measures.get(0);
            if (m.getWeight() != null) weight = m.getWeight().doubleValue();
            if (m.getHeight() != null) height = m.getHeight().doubleValue();
            if (m.getWaist() != null) waist = m.getWaist().doubleValue();
            if (m.getChest() != null) chest = m.getChest().doubleValue();
            if (m.getLeftArm() != null) leftArm = m.getLeftArm().doubleValue();
            if (m.getRightArm() != null) rightArm = m.getRightArm().doubleValue();
            if (m.getHip() != null) hip = m.getHip().doubleValue();
            if (m.getLeftThigh() != null) leftThigh = m.getLeftThigh().doubleValue();
            if (m.getDateCreated() != null) lastUpdated = m.getDateCreated().toString();

            if (weight != null && height != null && height > 0) {
                double hMeters = height > 3.0 ? height / 100.0 : height;
                double rawBmi = weight / (hMeters * hMeters);
                bmi = BigDecimal.valueOf(rawBmi).setScale(1, RoundingMode.HALF_UP).doubleValue();
                if (bmi < 18.5) bmiCategory = "Bajo Peso";
                else if (bmi < 25.0) bmiCategory = "Peso Saludable";
                else if (bmi < 30.0) bmiCategory = "Sobrepeso / Masa Muscular";
                else bmiCategory = "Obesidad";
            }
        }

        return ClientDashboardOverviewDTO.BiometricsDTO.builder()
                .userId(userId)
                .fullName(fullName)
                .weight(weight)
                .height(height)
                .bmi(bmi)
                .bmiCategory(bmiCategory)
                .waist(waist)
                .chest(chest)
                .leftArm(leftArm)
                .rightArm(rightArm)
                .hip(hip)
                .leftThigh(leftThigh)
                .goal(prefs != null && prefs.getGoal() != null ? prefs.getGoal() : "Hipertrofia y Recomposición Corporal")
                .limitations(prefs != null && prefs.getLimitations() != null ? prefs.getLimitations() : "")
                .dietaryRestrictions(prefs != null && prefs.getDietaryRestrictions() != null ? prefs.getDietaryRestrictions() : "")
                .lastUpdated(lastUpdated)
                .build();
    }

    public Map<String, Object> getUserBiometricsAndRoutine(Integer userId) {
        UserProfileEntity user = userRepo.findById(userId)
                .orElseThrow(() -> new NoSuchElementException("Socio no encontrado con ID #" + userId));
        String fullName = ((user.getNameUser() != null ? user.getNameUser() : "") + " " +
                (user.getLastName() != null ? user.getLastName() : "")).trim();

        Map<String, Object> res = new LinkedHashMap<>();
        res.put("biometrics", buildBiometricsDTO(userId, fullName));
        res.put("activeRoutine", buildActiveRoutineDTO(userId));
        return res;
    }

    @Transactional
    public Map<String, Object> saveBiometricsAndGenerateRoutine(Integer userId, Map<String, Object> payload) {
        UserProfileEntity user = userRepo.findById(userId)
                .orElseThrow(() -> new NoSuchElementException("Socio no encontrado con ID #" + userId));
        String fullName = ((user.getNameUser() != null ? user.getNameUser() : "") + " " +
                (user.getLastName() != null ? user.getLastName() : "")).trim();

        // 1. Save new anthropometric measurement snapshot if any numeric value is present
        BigDecimal weight = toBigDecimal(payload.get("weight"));
        BigDecimal height = toBigDecimal(payload.get("height"));
        BigDecimal waist = toBigDecimal(payload.get("waist"));
        BigDecimal chest = toBigDecimal(payload.get("chest"));
        BigDecimal leftArm = toBigDecimal(payload.get("leftArm"));
        BigDecimal rightArm = toBigDecimal(payload.get("rightArm"));
        BigDecimal hip = toBigDecimal(payload.get("hip"));
        BigDecimal leftThigh = toBigDecimal(payload.get("leftThigh"));

        validatePositiveMeasure(weight, "El peso", 20.0, 400.0);
        validatePositiveMeasure(height, "La estatura", 0.5, 300.0);
        validatePositiveMeasure(waist, "La cintura", 20.0, 250.0);
        validatePositiveMeasure(chest, "El pecho", 20.0, 250.0);
        validatePositiveMeasure(leftArm, "El brazo izquierdo", 10.0, 100.0);
        validatePositiveMeasure(rightArm, "El brazo derecho", 10.0, 100.0);
        validatePositiveMeasure(hip, "La cadera", 20.0, 250.0);
        validatePositiveMeasure(leftThigh, "El muslo", 15.0, 150.0);

        if (weight != null || height != null || waist != null || chest != null || leftArm != null || hip != null) {
            UserMeasuresEntity m = new UserMeasuresEntity();
            m.setIdUser(userId);
            m.setWeight(weight);
            m.setHeight(height);
            m.setWaist(waist);
            m.setChest(chest);
            m.setLeftArm(leftArm);
            m.setRightArm(rightArm != null ? rightArm : leftArm);
            m.setHip(hip);
            m.setLeftThigh(leftThigh);
            m.setRightThigh(leftThigh);
            m.setDateCreated(LocalDateTime.now());
            userMeasuresRepo.save(m);
        }

        // 2. Save or update UserPreferencesEntity
        String goal = payload.get("goal") != null ? String.valueOf(payload.get("goal")).trim() : null;
        String limitations = payload.get("limitations") != null ? String.valueOf(payload.get("limitations")).trim() : null;
        String dietary = payload.get("dietaryRestrictions") != null ? String.valueOf(payload.get("dietaryRestrictions")).trim() : null;

        if (goal != null || limitations != null || dietary != null) {
            UserPreferencesEntity prefs = userPreferencesRepo.findByIdUser(userId)
                    .orElseGet(() -> {
                        UserPreferencesEntity p = new UserPreferencesEntity();
                        p.setIdUser(userId);
                        return p;
                    });
            if (goal != null) prefs.setGoal(goal);
            if (limitations != null) prefs.setLimitations(limitations);
            if (dietary != null) prefs.setDietaryRestrictions(dietary);
            userPreferencesRepo.save(prefs);
        }

        // 3. Trigger AI Workout Routine generation if requested
        boolean generateRoutine = Boolean.TRUE.equals(payload.get("generateRoutine"));
        if (generateRoutine && user.getEmail() != null) {
            userService.generarYEnviarPlanParaUsuario(user.getEmail());

            NotificationEntity notif = new NotificationEntity();
            notif.setUserId(userId);
            notif.setNotificationMessage("⚡ Tu nuevo Plan de Entrenamiento Inteligente de 4 semanas ha sido calibrado por IA.");
            notif.setNotificationStatus("UNREAD");
            notif.setDateSent(LocalDateTime.now());
            notificationRepo.save(notif);
        }

        Map<String, Object> res = new LinkedHashMap<>();
        res.put("biometrics", buildBiometricsDTO(userId, fullName));
        res.put("activeRoutine", buildActiveRoutineDTO(userId));
        res.put("message", generateRoutine
                ? "¡Ficha biométrica guardada y Plan de Entrenamiento IA de 4 semanas generado con éxito!"
                : "¡Medidas corporales y objetivos actualizados exitosamente!");
        return res;
    }

    @Transactional
    public Map<String, Object> registerCheckIn(String identifier, String authenticatedPrincipal) {
        String target = (identifier != null && !identifier.isBlank()) ? identifier.trim() : authenticatedPrincipal;
        UserProfileEntity user = resolveUserByPrincipalOrIdentifier(target);
        if (user == null) {
            throw new NoSuchElementException("No se encontró ningún socio con el documento, correo o código: " + target);
        }

        Integer userId = user.getIdUser();
        String fullName = ((user.getNameUser() != null ? user.getNameUser() : "") + " " +
                (user.getLastName() != null ? user.getLastName() : "")).trim();
        String memberCode = String.format("GW-%04d", userId);

        Optional<UserMembershipEntity> mbsOpt = membershipRepo.findByUserId(userId);
        String planName = "Membresía General";
        String mbsStatus = "ACTIVA";
        if (mbsOpt.isPresent()) {
            UserMembershipEntity mbs = mbsOpt.get();
            if (mbs.getTypeMembershipId() != null) {
                planName = membershipTypeRepo.findById(mbs.getTypeMembershipId())
                        .map(MembershipTypeEntity::getNameMembership)
                        .orElse("Membresía General");
            }
            if (mbs.getExpirationDate() != null && mbs.getExpirationDate().isBefore(LocalDate.now(java.time.ZoneId.of("America/Bogota")))) {
                mbsStatus = "VENCIDA";
            }
            if (Boolean.FALSE.equals(mbs.getActive())) {
                mbsStatus = "INACTIVA";
            }
        }
        if ("VENCIDA".equals(mbsStatus) || "INACTIVA".equals(mbsStatus)) {
            throw new IllegalStateException("Acceso denegado: la membresía de " + fullName
                    + " se encuentra " + mbsStatus + ". Por favor renueva el plan para registrar ingreso.");
        }

        UserRecordEntity record = new UserRecordEntity();
        record.setUserId(userId);
        record.setCheckInTime(LocalDateTime.now());
        userRecordRepo.save(record);

        NotificationEntity notif = new NotificationEntity();
        notif.setUserId(userId);
        notif.setNotificationMessage("✅ Check-in de acceso registrado hoy a las " +
                LocalDateTime.now().format(DateTimeFormatter.ofPattern("HH:mm")) + " en sede Steel Body Gym.");
        notif.setNotificationStatus("UNREAD");
        notif.setDateSent(LocalDateTime.now());
        notificationRepo.save(notif);

        List<UserRecordEntity> records = userRecordRepo.findByUserIdOrderByCheckInTimeDesc(userId);
        LocalDateTime firstDayOfMonth = LocalDate.now().withDayOfMonth(1).atStartOfDay();
        long attendancesThisMonth = records.stream()
                .filter(r -> r.getCheckInTime() != null && !r.getCheckInTime().isBefore(firstDayOfMonth))
                .count();

        Map<String, Object> resp = new LinkedHashMap<>();
        resp.put("userId", userId);
        resp.put("fullName", fullName);
        resp.put("memberCode", memberCode);
        resp.put("planName", planName);
        resp.put("membershipStatus", mbsStatus);
        resp.put("attendancesThisMonth", attendancesThisMonth);
        resp.put("checkInTime", record.getCheckInTime().toString());
        resp.put("message", "¡Bienvenido(a), " + fullName + "! Asistencia #" + attendancesThisMonth + " del mes registrada.");
        return resp;
    }

    @Transactional
    public Map<String, Object> renewClientMembership(String authenticatedPrincipal, Map<String, Object> payload) {
        UserProfileEntity user = resolveUserByPrincipalOrIdentifier(authenticatedPrincipal);
        if (user == null) {
            throw new NoSuchElementException("Socio autenticado no encontrado.");
        }

        Integer membershipId = payload.get("membershipId") != null ? ((Number) payload.get("membershipId")).intValue() : 1;
        if (membershipId < 1 || membershipId > 3) {
            throw new IllegalArgumentException("El plan de membresía seleccionado no es válido.");
        }
        String paymentMethod = payload.get("paymentMethod") != null ? String.valueOf(payload.get("paymentMethod")) : "PSE";

        long amountCOP = 35000L;
        String planLabel = "General";
        if (membershipId == 2) {
            amountCOP = 60000L;
            planLabel = "Personalizado";
        } else if (membershipId == 3) {
            amountCOP = 350000L;
            planLabel = "VIP Anual";
        }

        Map<String, Object> checkoutData = new HashMap<>(payload);
        checkoutData.put("userId", user.getIdUser());
        checkoutData.put("membershipId", membershipId);
        checkoutData.put("amountInCents", amountCOP * 100L);
        checkoutData.put("currency", "COP");
        checkoutData.put("paymentMethod", paymentMethod);
        checkoutData.put("customerEmail", user.getEmail());

        PaymentTransactionEntity tx = paymentOrchestrationService.processOnlineCheckout("DIRECT", checkoutData);

        Map<String, Object> resp = new LinkedHashMap<>();
        resp.put("reference", tx.getReference());
        resp.put("status", tx.getStatus().name());
        resp.put("planName", planLabel);
        resp.put("amountCOP", amountCOP);
        resp.put("gatewayTransactionId", tx.getGatewayTransactionId());
        resp.put("metadata", tx.getMetadata());
        resp.put("message", tx.getStatus().name().equals("APPROVED")
                ? "¡Pago en línea aprobado! Tu membresía " + planLabel + " ya se encuentra ACTIVA."
                : "La transacción fue rechazada por la entidad financiera.");
        return resp;
    }

    public List<Map<String, Object>> getNotificationsForUser(String authenticatedPrincipal) {
        UserProfileEntity user = resolveUserByPrincipalOrIdentifier(authenticatedPrincipal);
        List<Map<String, Object>> list = new ArrayList<>();

        if (user != null) {
            Iterable<NotificationEntity> allNotifs = notificationRepo.findAll();
            List<NotificationEntity> userNotifs = new ArrayList<>();
            for (NotificationEntity n : allNotifs) {
                if (user.getIdUser().equals(n.getUserId())) {
                    userNotifs.add(n);
                }
            }
            userNotifs.sort((a, b) -> {
                LocalDateTime da = a.getDateSent() != null ? a.getDateSent() : LocalDateTime.MIN;
                LocalDateTime db = b.getDateSent() != null ? b.getDateSent() : LocalDateTime.MIN;
                return db.compareTo(da);
            });

            for (int i = 0; i < Math.min(userNotifs.size(), 6); i++) {
                NotificationEntity n = userNotifs.get(i);
                Map<String, Object> item = new LinkedHashMap<>();
                item.put("id", n.getId());
                item.put("message", n.getNotificationMessage());
                item.put("time", n.getDateSent() != null ? formatTimeAgo(Timestamp.valueOf(n.getDateSent())) : "Reciente");
                item.put("type", "USER");
                list.add(item);
            }
        }

        // Also include top active machine maintenance alerts if list is short
        List<DashboardOverviewDTO.EquipmentAlertDTO> alerts = buildEquipmentAlerts();
        for (int i = 0; i < Math.min(alerts.size(), 3); i++) {
            DashboardOverviewDTO.EquipmentAlertDTO a = alerts.get(i);
            Map<String, Object> item = new LinkedHashMap<>();
            item.put("id", 9000 + a.getId());
            item.put("message", "🔧 " + a.getMachineName() + ": " + a.getIssue());
            item.put("time", a.getReportedTime());
            item.put("type", "MAINTENANCE");
            list.add(item);
        }

        return list;
    }

    private BigDecimal toBigDecimal(Object val) {
        if (val == null || String.valueOf(val).isBlank()) return null;
        try {
            return new BigDecimal(String.valueOf(val).trim());
        } catch (Exception e) {
            return null;
        }
    }

    private void validatePositiveMeasure(BigDecimal value, String label, double min, double max) {
        if (value == null) return;
        double d = value.doubleValue();
        if (d < min || d > max) {
            throw new IllegalArgumentException(label + " debe estar entre " + min + " y " + max + ".");
        }
    }
}
