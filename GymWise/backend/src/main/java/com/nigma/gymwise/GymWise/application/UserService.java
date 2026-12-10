package com.nigma.gymwise.GymWise.application;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;
import tools.jackson.databind.json.JsonMapper;
import com.nigma.gymwise.GymWise.domain.model.UserProfile;
import com.nigma.gymwise.GymWise.domain.port.IUserRepository;
import com.nigma.gymwise.GymWise.infrastructure.adapter.IUserCrudRepository;
import com.nigma.gymwise.GymWise.infrastructure.dto.FindDataPlanUserDTO;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.event.EventListener;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.transaction.annotation.Transactional;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.MediaType;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.web.client.RestClient;
import lombok.Data;

import java.time.Duration;

import java.util.ArrayList;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import com.nigma.gymwise.GymWise.infrastructure.adapter.IIaRecommendationCrudRepository;
import com.nigma.gymwise.GymWise.infrastructure.adapter.IUserMeasuresCrudRepository;
import com.nigma.gymwise.GymWise.infrastructure.adapter.IUserPreferencesCrudRepository;
import com.nigma.gymwise.GymWise.infrastructure.entity.IaRecommendationEntity;
import com.nigma.gymwise.GymWise.infrastructure.entity.UserMeasuresEntity;
import com.nigma.gymwise.GymWise.infrastructure.entity.UserPreferencesEntity;
import lombok.extern.slf4j.Slf4j;

import java.util.Date;
import java.util.Map;

@Slf4j
public class UserService {

    public static String normalizeGender(String gender) {
        if (gender == null || gender.isBlank()) {
            return gender;
        }
        String clean = gender.trim();
        if ("M".equalsIgnoreCase(clean) || "Masculino".equalsIgnoreCase(clean) || "Male".equalsIgnoreCase(clean)) {
            return "Masculino";
        }
        if ("F".equalsIgnoreCase(clean) || "Femenino".equalsIgnoreCase(clean) || "Female".equalsIgnoreCase(clean)) {
            return "Femenino";
        }
        return clean;
    }

    @EventListener(ApplicationReadyEvent.class)
    public void normalizeLegacyGenderRecordsOnStartup() {
        try {
            int updatedMales = iUserCrudRepository.normalizeMaleGenders();
            int updatedFemales = iUserCrudRepository.normalizeFemaleGenders();
            if (updatedMales > 0 || updatedFemales > 0) {
                log.info("Normalización de género completada en BD: {} -> Masculino, {} -> Femenino", updatedMales, updatedFemales);
            }
        } catch (Exception e) {
            log.warn("No se pudo ejecutar la normalización inicial de género: {}", e.getMessage());
        }
    }

    private static final java.time.ZoneId COLOMBIA_ZONE = java.time.ZoneId.of("America/Bogota");
    private static final Pattern EMAIL_PATTERN = Pattern.compile("^[A-Za-z0-9._%+-]+@[A-Za-z0-9.-]+\\.[A-Za-z]{2,10}$");
    private static final Pattern DIGITS_DOC_PATTERN = Pattern.compile("^[0-9]{6,15}$");
    private static final Pattern DIGITS_PHONE_PATTERN = Pattern.compile("^[0-9]{10,15}$");

    /**
     * Valida y normaliza un perfil de usuario para registro público o gestión administrativa,
     * garantizando campos obligatorios, edad mínima (>= 13 años), unicidad y contraseña segura.
     */
    public static void validateAndPrepareProfile(UserProfile userProfile, IUserRepository repository, boolean isCreate) {
        if (userProfile == null) {
            throw new IllegalArgumentException("Los datos del usuario son obligatorios.");
        }
        userProfile.setNameUser(userProfile.getNameUser() != null ? userProfile.getNameUser().trim() : null);
        userProfile.setLastName(userProfile.getLastName() != null ? userProfile.getLastName().trim() : null);
        userProfile.setNDocument(userProfile.getNDocument() != null ? userProfile.getNDocument().trim() : null);
        userProfile.setEmail(userProfile.getEmail() != null ? userProfile.getEmail().trim().toLowerCase() : null);
        userProfile.setPhoneNumber(userProfile.getPhoneNumber() != null ? userProfile.getPhoneNumber().trim() : null);
        userProfile.setGender(normalizeGender(userProfile.getGender()));

        if (userProfile.getBirthdate() == null) {
            throw new IllegalArgumentException("La fecha de nacimiento es obligatoria.");
        }
        int age = java.time.Period.between(userProfile.getBirthdate(), java.time.LocalDate.now(COLOMBIA_ZONE)).getYears();
        if (age < 13) {
            throw new IllegalArgumentException("El usuario debe tener al menos 13 años.");
        }
        if (age > 120) {
            throw new IllegalArgumentException("La fecha de nacimiento ingresada no es válida.");
        }

        if (userProfile.getNDocument() == null || !DIGITS_DOC_PATTERN.matcher(userProfile.getNDocument()).matches()) {
            throw new IllegalArgumentException("El número de documento debe contener entre 6 y 15 dígitos numéricos.");
        }
        if (userProfile.getNameUser() == null || userProfile.getNameUser().isBlank()
                || userProfile.getLastName() == null || userProfile.getLastName().isBlank()) {
            throw new IllegalArgumentException("Los nombres y apellidos son obligatorios.");
        }
        if (userProfile.getEmail() == null || !EMAIL_PATTERN.matcher(userProfile.getEmail()).matches()) {
            throw new IllegalArgumentException("El formato del correo electrónico no es válido.");
        }
        if (userProfile.getPhoneNumber() == null || !DIGITS_PHONE_PATTERN.matcher(userProfile.getPhoneNumber()).matches()) {
            throw new IllegalArgumentException("El celular debe contener entre 10 y 15 dígitos numéricos.");
        }
        if (!"Masculino".equals(userProfile.getGender()) && !"Femenino".equals(userProfile.getGender())) {
            throw new IllegalArgumentException("Debes seleccionar un género válido (Masculino o Femenino).");
        }
        if (isCreate) {
            if (userProfile.getPasswordUser() == null || userProfile.getPasswordUser().length() < 6) {
                throw new IllegalArgumentException("La contraseña es obligatoria y debe tener al menos 6 caracteres.");
            }
        } else if (userProfile.getPasswordUser() != null && !userProfile.getPasswordUser().isEmpty()
                && userProfile.getPasswordUser().length() < 6) {
            throw new IllegalArgumentException("La nueva contraseña debe tener al menos 6 caracteres.");
        }

        Integer currentId = userProfile.getIdUser();
        List<UserProfile> existingDocs = repository.findByNDocument(userProfile.getNDocument());
        if (existingDocs != null && existingDocs.stream().anyMatch(u -> !isCreate ? !u.getIdUser().equals(currentId) : true)) {
            throw new IllegalArgumentException("El número de documento ya se encuentra registrado.");
        }
        List<UserProfile> existingEmails = repository.findByEmail(userProfile.getEmail());
        if (existingEmails != null && existingEmails.stream().anyMatch(u -> !isCreate ? !u.getIdUser().equals(currentId) : true)) {
            throw new IllegalArgumentException("El correo electrónico ya se encuentra registrado.");
        }
        List<UserProfile> existingPhones = repository.findByPhoneNumber(userProfile.getPhoneNumber());
        if (existingPhones != null && existingPhones.stream().anyMatch(u -> !isCreate ? !u.getIdUser().equals(currentId) : true)) {
            throw new IllegalArgumentException("El número de teléfono ya se encuentra registrado.");
        }
    }

    // [4] Métodos existentes de gestión de usuarios
    @Transactional
    public UserProfile save(UserProfile userProfile, org.springframework.web.multipart.MultipartFile multipartFile) throws java.io.IOException {
        boolean isCreate = (userProfile != null && userProfile.getIdUser() == null);
        validateAndPrepareProfile(userProfile, iUserRepository, isCreate);

        if (multipartFile != null && !multipartFile.isEmpty()) {
            userProfile.setUrlImg(uploadFile.upload(multipartFile));
        }

        if (isCreate) {
            // Prevent privilege escalation on unauthenticated or non-admin user creation
            if (!isCurrentUserAdmin()) {
                userProfile.setIdRol(3);
            } else if (userProfile.getIdRol() == null) {
                userProfile.setIdRol(3);
            }
            userProfile.setPasswordUser(passwordEncoder.encode(userProfile.getPasswordUser()));
        } else {
            UserProfile existing = iUserRepository.findById(userProfile.getIdUser());
            if (existing != null) {
                if (!isCurrentUserAdmin()) {
                    userProfile.setIdRol(existing.getIdRol());
                }
                if (userProfile.getPasswordUser() == null || userProfile.getPasswordUser().isEmpty()) {
                    userProfile.setPasswordUser(existing.getPasswordUser());
                } else {
                    userProfile.setPasswordUser(passwordEncoder.encode(userProfile.getPasswordUser()));
                }
                if ((userProfile.getUrlImg() == null || userProfile.getUrlImg().isEmpty())
                        && (multipartFile == null || multipartFile.isEmpty())) {
                    userProfile.setUrlImg(existing.getUrlImg());
                }
            }
        }

        if (userProfile.getUrlImg() == null || userProfile.getUrlImg().isEmpty()) {
            if ("Masculino".equalsIgnoreCase(userProfile.getGender())) {
                userProfile.setUrlImg("https://res.cloudinary.com/zdf9yijx/image/upload/v1790989821/icono_hombre.jpg");
            } else if ("Femenino".equalsIgnoreCase(userProfile.getGender())) {
                userProfile.setUrlImg("https://res.cloudinary.com/zdf9yijx/image/upload/v1790989887/icono_mujer.jpg");
            }
        }

        return iUserRepository.save(userProfile);
    }

    private boolean isCurrentUserAdmin() {
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        if (authentication == null || !authentication.isAuthenticated()) {
            return false;
        }
        return authentication.getAuthorities().stream()
                .anyMatch(a -> "ROLE_1".equals(a.getAuthority()));
    }

    @Transactional(readOnly = true)
    public UserProfile findById(Integer id) {
        return iUserRepository.findById(id);
    }

    @Transactional(readOnly = true)
    public List<UserProfile> findAll() {
        List<UserProfile> allUsers = iUserRepository.findAll();
        allUsers.forEach(u -> u.setGender(normalizeGender(u.getGender())));
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        if (authentication != null) {
            boolean isTrainer = authentication.getAuthorities().stream()
                    .anyMatch(a -> a.getAuthority().equals("ROLE_2"));
            if (isTrainer) {
                return allUsers.stream().filter(u -> u.getIdRol() != null && u.getIdRol() == 3).collect(Collectors.toList());
            }
        }
        return allUsers;
    }

    @Transactional
    public void deleteById(Integer id) {
        iUserRepository.deleteById(id);
    }

    @Transactional(readOnly = true)
    public UserProfile findByEmail(String email) {
        List<UserProfile> users = iUserRepository.findByEmail(email);
        if (users != null && !users.isEmpty()) {
            return users.get(0);
        }
        return null;
    }

    @Transactional(readOnly = true)
    public UserProfile findByEmailOrDocument(String identifier) {
        if (identifier == null || identifier.trim().isEmpty()) {
            return null;
        }
        String cleanId = identifier.trim();
        List<UserProfile> users = iUserRepository.findByEmail(cleanId);
        if (users != null && !users.isEmpty()) {
            return users.get(0);
        }
        List<UserProfile> byDoc = iUserRepository.findByNDocument(cleanId);
        if (byDoc != null && !byDoc.isEmpty()) {
            return byDoc.get(0);
        }
        return null;
    }

    @Data
    @JsonIgnoreProperties(ignoreUnknown = true)
    public static class WorkoutPlan {
        private PlanContainer plan;

        @Data
        @JsonIgnoreProperties(ignoreUnknown = true)
        public static class PlanContainer {
            private List<Week> semanas;
        }

        @Data
        @JsonIgnoreProperties(ignoreUnknown = true)
        public static class Week {
            private int numero;
            private List<Day> dias;
        }

        @Data
        @JsonIgnoreProperties(ignoreUnknown = true)
        public static class Day {
            private String nombre;
            private List<Exercise> ejercicios;
        }

        @Data
        @JsonIgnoreProperties(ignoreUnknown = true)
        public static class Exercise {
            private String nombre;
            private String series;
            private String repeticiones;
            private String descanso;
            private String nota;
        }
    }

    private final IUserRepository iUserRepository;
    private final IUserCrudRepository iUserCrudRepository;
    private final JavaMailSender javaMailSender;
    private final BCryptPasswordEncoder passwordEncoder;
    private final UploadFile uploadFile;
    private final IUserMeasuresCrudRepository userMeasuresCrudRepository;
    private final IUserPreferencesCrudRepository userPreferencesCrudRepository;
    private final IIaRecommendationCrudRepository iaRecommendationCrudRepository;

    private final RestClient restClient;
    private final ObjectMapper objectMapper = JsonMapper.builder().findAndAddModules().build();
    private final Pattern numberPattern = Pattern.compile("\\d+(\\s*-\\s*\\d+)?");
    private volatile java.time.Instant geminiCooldownUntil = java.time.Instant.EPOCH;

    @Value("${gemini.api.key}")
    private String apiKey;

    @Value("${gemini.model:gemini-1.5-flash}")
    private String geminiModel;

    @Value("${gymwise.scheduling.enabled:false}")
    private boolean schedulingEnabled;

    @Value("${gymwise.routine-email.enabled:false}")
    private boolean routineEmailEnabled;

    private final String PROMPT = """
            Eres un entrenador personal y preparador físico de élite del gimnasio Steel Body Gym.
            Genera un plan de entrenamiento estructurado, seguro y adaptativo de 4 semanas para el siguiente socio:

            DATOS BIOMÉTRICOS Y PERFIL DEL SOCIO:
            - Nombre: %s
            - Edad: %d años
            - Género: %s
            - Estatura: %s
            - Peso Actual: %s (IMC: %s)
            - Historial y Evolución Antropométrica:
            %s
            - Objetivo Principal: %s
            - Limitaciones / Lesiones Médicas: %s

            PAUTAS METODOLÓGICAS ESTRICTAS:
            1. SEGURIDAD BIOMECÁNICA: Respeta estrictamente las limitaciones y lesiones médicas señaladas (evita ejercicios con impacto o sobrecarga en articulaciones o zonas comprometidas).
            2. PERIODIZACIÓN: Estructura exactamente 4 semanas de progresión lógica (ej: Semana 1 Adaptación, Semana 2 Intensificación, Semana 3 Carga máxima, Semana 4 Descarga activa / consolidación).
            3. ADAPTACIÓN AL PROGRESO: Si el historial muestra estancamiento o recomposición, ajusta los rangos de repetición y descansos según corresponda.
            4. FORMATO DE SERIES Y REPS: Los campos "series" y "repeticiones" DEBEN contener ÚNICAMENTE números en formato "X" o "X-Y" (ej: "3", "8-12", "12-15").

            ESTRUCTURA JSON EXACTA DE SALIDA:
            {
                "plan": {
                    "semanas": [
                        {
                            "numero": 1,
                            "dias": [
                                {
                                    "nombre": "Día 1: Empuje (Pecho, Hombro y Tríceps)",
                                    "ejercicios": [
                                        {
                                            "nombre": "Press de banca plano con barra",
                                            "series": "4",
                                            "repeticiones": "8-10",
                                            "descanso": "90 seg",
                                            "nota": "Fase excéntrica controlada en 2 segundos"
                                        }
                                    ]
                                }
                            ]
                        }
                    ]
                }
            }

            REGLAS ESTRICTAS DE RESPUESTA:
            - Responde ÚNICAMENTE con el objeto JSON válido.
            - NO incluyas bloques de código markdown (sin ```json ni ```).
            - NO agregues texto conversacional introductorio ni conclusiones.
            """;

    public UserService(IUserRepository iUserRepository,
            IUserCrudRepository iUserCrudRepository,
            JavaMailSender javaMailSender,
            BCryptPasswordEncoder passwordEncoder,
            UploadFile uploadFile,
            IUserMeasuresCrudRepository userMeasuresCrudRepository,
            IUserPreferencesCrudRepository userPreferencesCrudRepository,
            IIaRecommendationCrudRepository iaRecommendationCrudRepository) {
        this.iUserRepository = iUserRepository;
        this.iUserCrudRepository = iUserCrudRepository;
        this.javaMailSender = javaMailSender;
        this.passwordEncoder = passwordEncoder;
        this.uploadFile = uploadFile;
        this.userMeasuresCrudRepository = userMeasuresCrudRepository;
        this.userPreferencesCrudRepository = userPreferencesCrudRepository;
        this.iaRecommendationCrudRepository = iaRecommendationCrudRepository;

        SimpleClientHttpRequestFactory requestFactory = new SimpleClientHttpRequestFactory();
        requestFactory.setConnectTimeout(Duration.ofMillis(4000));
        requestFactory.setReadTimeout(Duration.ofMillis(12000));
        this.restClient = RestClient.builder().requestFactory(requestFactory).build();
    }

    @Scheduled(cron = "${gymwise.scheduling.routine-cron:0 0 8 * * ?}")
    public void notificacionEmail() {
        if (!schedulingEnabled) {
            log.info("Tarea programada de rutinas en estado apagado (gymwise.scheduling.enabled=false). Omitiendo ejecución automática.");
            return;
        }

        log.info("Iniciando tarea programada: Generación automática de rutinas de entrenamiento con IA...");

        try {
            List<String> emails = iUserCrudRepository.findEmailDateExpired();
            log.info("Total de socios identificados para renovación o generación de plan: {}", emails.size());

            int successCount = 0;
            int errorCount = 0;

            for (String email : emails) {
                try {
                    WorkoutPlan plan = generarYEnviarPlanParaUsuario(email);
                    if (plan != null) {
                        successCount++;
                    } else {
                        errorCount++;
                    }
                } catch (Exception ex) {
                    errorCount++;
                    log.error("Fallo individual procesando plan para {}: {}", email, ex.getMessage());
                }
            }

            log.info("Tarea programada de rutinas finalizada. Exitosos: {}, Fallidos: {}", successCount, errorCount);
        } catch (Exception e) {
            log.error("Error general en el lote de generación de rutinas: {}", e.getMessage(), e);
        }
    }

    public WorkoutPlan generarYEnviarPlanParaUsuario(String email) {
        UserProfile user = findByEmail(email);
        if (user == null) {
            log.warn("Usuario con email {} no encontrado en el sistema. Omitiendo generación de rutina.", email);
            return null;
        }

        Integer userId = user.getIdUser();
        UserPreferencesEntity preferences = userPreferencesCrudRepository.findByIdUser(userId).orElse(null);
        List<UserMeasuresEntity> measures = userMeasuresCrudRepository.findMeasuresHistoryByUserId(userId);

        String prompt = construirPromptParaUsuario(user, preferences, measures);
        WorkoutPlan plan = ejecutarLlamadaGeminiConReintentos(email, prompt);

        if (plan == null || plan.getPlan() == null) {
            log.warn("Gemini no disponible para {}. Generando plan adaptativo mediante motor heurístico de contingencia...", email);
            plan = generarPlanFallback(user, preferences, measures);
        }

        if (plan == null || plan.getPlan() == null) {
            log.error("No se pudo obtener ni estructurar el plan de entrenamiento para {}", email);
            return null;
        }

        procesarPlan(plan);

        // 1. Guardar la rutina generada en la tabla ia_recommendation para registrar date_created y evitar repeticiones diarias
        try {
            IaRecommendationEntity rec = new IaRecommendationEntity();
            rec.setIdUser(userId);
            rec.setDateCreated(new Date());
            rec.setRecommendationText(construirMensaje(plan));
            iaRecommendationCrudRepository.save(rec);
            log.info("Rutina generada por IA guardada exitosamente en BD para usuario #{} ({})", userId, email);
        } catch (Exception ex) {
            log.error("Error guardando recomendación de IA en BD para usuario #{}: {}", userId, ex.getMessage(), ex);
        }

        // 2. Enviar correo al socio con su rutina en segundo plano solo si el envío está habilitado
        if (routineEmailEnabled) {
            final WorkoutPlan asyncPlan = plan;
            final UserProfile asyncUser = user;
            Thread.ofVirtual().name("routine-mail-" + userId).start(() -> enviarEmail(email, asyncPlan, asyncUser));
        } else {
            log.info("Envío de correo de rutina apagado (gymwise.routine-email.enabled=false). Omitiendo envío a {}", email);
        }

        return plan;
    }

    public String construirPromptParaUsuario(
            UserProfile user,
            UserPreferencesEntity preferences,
            List<UserMeasuresEntity> measures) {

        String fullName = (user.getNameUser() + " " + (user.getLastName() != null ? user.getLastName() : "")).trim();
        int age = 25;
        if (user.getBirthdate() != null) {
            age = java.time.Period.between(user.getBirthdate(), java.time.LocalDate.now()).getYears();
        }
        String gender = user.getGender() != null && !user.getGender().trim().isEmpty() ? user.getGender().trim() : "No especificado";

        String goal = (preferences != null && preferences.getGoal() != null && !preferences.getGoal().trim().isEmpty())
                ? preferences.getGoal().trim()
                : "Acondicionamiento físico general, fuerza y salud integral";

        String limitations = (preferences != null && preferences.getLimitations() != null && !preferences.getLimitations().trim().isEmpty())
                ? preferences.getLimitations().trim()
                : "Ninguna lesión ni limitación médica reportada";

        String currentWeight = "70.0 kg";
        String heightStr = "1.70 m";
        String imcStr = "Normal";

        if (measures != null && !measures.isEmpty()) {
            UserMeasuresEntity latest = measures.get(0);
            if (latest.getWeight() != null) {
                currentWeight = String.format("%.1f kg", latest.getWeight().doubleValue());
            }
            if (latest.getHeight() != null && latest.getHeight().doubleValue() > 0) {
                double h = latest.getHeight().doubleValue();
                if (h > 3.0) h = h / 100.0; // cm a metros si aplica
                heightStr = String.format("%.2f m", h);
                if (latest.getWeight() != null) {
                    double imc = latest.getWeight().doubleValue() / (h * h);
                    imcStr = String.format("%.1f", imc);
                }
            }
        }

        String evolutionSummary = construirResumenEvolucion(measures);

        return String.format(PROMPT,
                fullName,
                age,
                gender,
                heightStr,
                currentWeight,
                imcStr,
                evolutionSummary,
                goal,
                limitations);
    }

    public String construirResumenEvolucion(List<UserMeasuresEntity> measuresHistory) {
        if (measuresHistory == null || measuresHistory.isEmpty()) {
            return "Sin tomas antropométricas previas. Considerar como socio en fase inicial de acondicionamiento general.";
        }

        if (measuresHistory.size() == 1) {
            UserMeasuresEntity m = measuresHistory.get(0);
            StringBuilder sb = new StringBuilder("Primera toma de referencia (Línea base):");
            if (m.getWeight() != null) sb.append(String.format(" Peso: %.1f kg.", m.getWeight().doubleValue()));
            if (m.getHeight() != null) sb.append(String.format(" Estatura: %.2f m.", m.getHeight().doubleValue()));
            if (m.getWaist() != null) sb.append(String.format(" Cintura: %.1f cm.", m.getWaist().doubleValue()));
            if (m.getChest() != null) sb.append(String.format(" Pecho: %.1f cm.", m.getChest().doubleValue()));
            if (m.getLeftArm() != null) sb.append(String.format(" Brazo: %.1f cm.", m.getLeftArm().doubleValue()));
            return sb.toString();
        }

        // 2 o más registros: comparamos la más reciente con la toma previa/inicial (hasta 3 tomas)
        UserMeasuresEntity current = measuresHistory.get(0);
        UserMeasuresEntity oldest = measuresHistory.get(Math.min(measuresHistory.size() - 1, 2));

        StringBuilder sb = new StringBuilder();
        sb.append("Evolución comparativa reciente (últimas ").append(Math.min(measuresHistory.size(), 3)).append(" tomas):\n");

        if (current.getWeight() != null && oldest.getWeight() != null) {
            double deltaWeight = current.getWeight().doubleValue() - oldest.getWeight().doubleValue();
            sb.append(String.format("  * Peso corporal: Inició en %.1f kg -> Actual en %.1f kg (Variación: %+.1f kg).\n",
                    oldest.getWeight().doubleValue(), current.getWeight().doubleValue(), deltaWeight));
        } else if (current.getWeight() != null) {
            sb.append(String.format("  * Peso actual: %.1f kg.\n", current.getWeight().doubleValue()));
        }

        if (current.getWaist() != null && oldest.getWaist() != null) {
            double deltaWaist = current.getWaist().doubleValue() - oldest.getWaist().doubleValue();
            sb.append(String.format("  * Perímetro de cintura: Inició en %.1f cm -> Actual en %.1f cm (Variación: %+.1f cm).\n",
                    oldest.getWaist().doubleValue(), current.getWaist().doubleValue(), deltaWaist));
        }

        if (current.getChest() != null && oldest.getChest() != null) {
            double deltaChest = current.getChest().doubleValue() - oldest.getChest().doubleValue();
            sb.append(String.format("  * Perímetro de pecho: Inició en %.1f cm -> Actual en %.1f cm (Variación: %+.1f cm).\n",
                    oldest.getChest().doubleValue(), current.getChest().doubleValue(), deltaChest));
        }

        if (current.getLeftArm() != null && oldest.getLeftArm() != null) {
            double deltaArm = current.getLeftArm().doubleValue() - oldest.getLeftArm().doubleValue();
            sb.append(String.format("  * Brazo: Inició en %.1f cm -> Actual en %.1f cm (Variación: %+.1f cm).\n",
                    oldest.getLeftArm().doubleValue(), current.getLeftArm().doubleValue(), deltaArm));
        }

        if (current.getWeight() != null && oldest.getWeight() != null && current.getWaist() != null && oldest.getWaist() != null) {
            double deltaWeight = current.getWeight().doubleValue() - oldest.getWeight().doubleValue();
            double deltaWaist = current.getWaist().doubleValue() - oldest.getWaist().doubleValue();

            if (deltaWaist < -1.0 && deltaWeight <= 0.5) {
                sb.append("  * Diagnóstico evolutivo: Recomposición corporal óptima (reducción de grasa visceral con preservación o ganancia de masa magra). Continuar progresión de sobrecarga.");
            } else if (deltaWeight < -1.5) {
                sb.append("  * Diagnóstico evolutivo: Pérdida de peso activa. Cuidar consumo proteico y mantener intensidad para preservar tejido muscular.");
            } else if (deltaWeight > 1.5 && deltaWaist <= 1.0) {
                sb.append("  * Diagnóstico evolutivo: Ganancia de masa muscular magra limpia. Continuar sobrecarga progresiva en ejercicios compuestos.");
            } else if (Math.abs(deltaWeight) < 0.5 && Math.abs(deltaWaist) < 0.5) {
                sb.append("  * Diagnóstico evolutivo: Meseta o fase de mantenimiento. Considerar variar estímulos, pausas o rangos de repetición.");
            }
        }

        return sb.toString();
    }

    private void procesarPlan(WorkoutPlan plan) {
        if (plan == null || plan.getPlan() == null || plan.getPlan().getSemanas() == null) {
            return;
        }
        for (WorkoutPlan.Week semana : plan.getPlan().getSemanas()) {
            if (semana.getDias() == null) continue;
            for (WorkoutPlan.Day dia : semana.getDias()) {
                if (dia.getEjercicios() == null) continue;
                for (WorkoutPlan.Exercise ejercicio : dia.getEjercicios()) {
                    ejercicio.setSeries(extraerNumero(ejercicio.getSeries()));
                    ejercicio.setRepeticiones(extraerNumero(ejercicio.getRepeticiones()));
                }
            }
        }
    }

    private String extraerNumero(String input) {
        if (input == null || input.trim().isEmpty())
            return "10";

        Matcher matcher = numberPattern.matcher(input.trim());
        if (matcher.find()) {
            return matcher.group().replaceAll("\\s+", "");
        }
        return "10"; // Valor por defecto si no encuentra números
    }

    private void enviarEmail(String email, WorkoutPlan plan, UserProfile user) {
        if (!routineEmailEnabled) {
            log.info("Envío de correo de rutina apagado (gymwise.routine-email.enabled=false). Omitiendo envío a {}", email);
            return;
        }
        try {
            jakarta.mail.internet.MimeMessage mimeMessage = javaMailSender.createMimeMessage();
            org.springframework.mail.javamail.MimeMessageHelper helper =
                    new org.springframework.mail.javamail.MimeMessageHelper(mimeMessage, true, "UTF-8");

            helper.setTo(email);
            helper.setSubject("⚡ Steel Body Gym: Tu Plan de Entrenamiento Personalizado (4 Semanas)");

            String plainText = construirMensaje(plan);
            String htmlText = construirMensajeHtml(plan, user);
            helper.setText(plainText, htmlText);

            javaMailSender.send(mimeMessage);
            log.info("Email HTML de rutina enviado exitosamente a: {}", email);
        } catch (Exception ex) {
            String errMsg = ex.getMessage() != null ? ex.getMessage() : "";
            if (errMsg.contains("Couldn't connect") || errMsg.contains("timed out") || errMsg.contains("MailConnectException")) {
                log.warn("SMTP inaccesible al enviar rutina HTML a {} ({}). Omitiendo reintento en texto plano.", email, errMsg);
                return;
            }
            log.warn("No se pudo enviar email HTML a {}: {}. Intentando fallback a texto plano...", email, errMsg);
            try {
                SimpleMailMessage message = new SimpleMailMessage();
                message.setTo(email);
                message.setSubject("Steel Body Gym: Tu Plan de Entrenamiento Personalizado (4 Semanas)");
                message.setText(construirMensaje(plan));
                javaMailSender.send(message);
                log.info("Email de rutina en texto plano enviado exitosamente a: {}", email);
            } catch (Exception innerEx) {
                log.warn("No se pudo enviar email en texto plano a {}: {}", email, innerEx.getMessage());
            }
        }
    }

    public String construirMensajeHtml(WorkoutPlan plan, UserProfile user) {
        String clientName = (user != null && user.getNameUser() != null) ? user.getNameUser() : "Socio";
        StringBuilder sb = new StringBuilder();
        sb.append("<!DOCTYPE html><html><head><meta charset='UTF-8'>");
        sb.append("<style>");
        sb.append("body { font-family: 'Segoe UI', Tahoma, Geneva, Verdana, sans-serif; background-color: #0b0f19; color: #f1f5f9; margin: 0; padding: 20px; }");
        sb.append(".container { max-width: 680px; margin: 0 auto; background: #131b2e; border: 1px solid #1e293b; border-radius: 16px; overflow: hidden; box-shadow: 0 10px 30px rgba(0,0,0,0.5); }");
        sb.append(".header { background: linear-gradient(135deg, #090c12 0%, #0f172a 55%, #0014ff 100%); padding: 32px 24px; text-align: center; border-bottom: 2px solid #2563eb; }");
        sb.append(".header h1 { margin: 0; font-size: 24px; color: #ffffff; letter-spacing: 0.5px; }");
        sb.append(".header p { margin: 8px 0 0; color: #cbd5e1; font-size: 14px; }");
        sb.append(".badge-hero { display: inline-block; background: rgba(37,99,235,0.25); border: 1px solid #60a5fa; color: #93c5fd; padding: 4px 14px; border-radius: 20px; font-size: 12px; font-weight: 600; text-transform: uppercase; margin-bottom: 12px; }");
        sb.append(".content { padding: 24px; }");
        sb.append(".greeting { font-size: 15px; color: #e2e8f0; margin-bottom: 20px; line-height: 1.5; }");
        sb.append(".week-card { background: #1e293b; border: 1px solid #334155; border-radius: 12px; margin-bottom: 20px; overflow: hidden; }");
        sb.append(".week-header { background: #0f172a; padding: 12px 18px; font-size: 15px; font-weight: 700; color: #38bdf8; border-bottom: 1px solid #334155; }");
        sb.append(".day-section { padding: 14px 18px; border-bottom: 1px solid #283548; }");
        sb.append(".day-section:last-child { border-bottom: none; }");
        sb.append(".day-title { font-size: 14px; font-weight: 600; color: #f8fafc; margin-bottom: 10px; }");
        sb.append(".exercise-item { background: #0f172a; border-radius: 8px; padding: 10px 14px; margin-bottom: 8px; border-left: 3px solid #2563eb; }");
        sb.append(".exercise-item:last-child { margin-bottom: 0; }");
        sb.append(".exercise-name { font-weight: 600; color: #ffffff; font-size: 14px; margin-bottom: 4px; }");
        sb.append(".meta-row { display: flex; flex-wrap: wrap; gap: 8px; font-size: 12px; margin-top: 4px; }");
        sb.append(".pill { background: rgba(37,99,235,0.2); color: #93c5fd; padding: 2px 8px; border-radius: 6px; font-weight: 600; display: inline-block; }");
        sb.append(".pill-rest { background: rgba(16,185,129,0.2); color: #6ee7b7; padding: 2px 8px; border-radius: 6px; font-weight: 600; display: inline-block; margin-left: 6px; }");
        sb.append(".exercise-note { font-size: 12px; color: #94a3b8; margin-top: 4px; font-style: italic; }");
        sb.append(".footer { background: #0f172a; padding: 20px; text-align: center; border-top: 1px solid #1e293b; color: #64748b; font-size: 12px; }");
        sb.append("</style></head><body>");

        sb.append("<div class='container'>");
        sb.append("<div class='header'>");
        sb.append("<span class='badge-hero'>Inteligencia Artificial Steel Body Gym</span>");
        sb.append("<h1>Tu Plan de Entrenamiento Personalizado</h1>");
        sb.append("<p>Diseñado científicamente para tus objetivos y condición física</p>");
        sb.append("</div>");

        sb.append("<div class='content'>");
        sb.append("<div class='greeting'>¡Hola, <strong>").append(clientName).append("</strong>! Aquí tienes tu nueva periodización de 4 semanas. Recuerda registrar cada sesión para que la IA continúe calibrando tus cargas:</div>");

        if (plan != null && plan.getPlan() != null && plan.getPlan().getSemanas() != null) {
            for (WorkoutPlan.Week semana : plan.getPlan().getSemanas()) {
                sb.append("<div class='week-card'>");
                sb.append("<div class='week-header'>SEMANA ").append(semana.getNumero()).append("</div>");
                if (semana.getDias() != null) {
                    for (WorkoutPlan.Day dia : semana.getDias()) {
                        sb.append("<div class='day-section'>");
                        sb.append("<div class='day-title'>• ").append(dia.getNombre()).append("</div>");
                        if (dia.getEjercicios() != null) {
                            for (WorkoutPlan.Exercise ej : dia.getEjercicios()) {
                                sb.append("<div class='exercise-item'>");
                                sb.append("<div class='exercise-name'>").append(ej.getNombre()).append("</div>");
                                sb.append("<div class='meta-row'>");
                                sb.append("<span class='pill'>").append(ej.getSeries()).append(" series × ").append(ej.getRepeticiones()).append(" reps</span>");
                                if (ej.getDescanso() != null && !ej.getDescanso().trim().isEmpty()) {
                                    sb.append("<span class='pill-rest'>⏱ ").append(ej.getDescanso()).append("</span>");
                                }
                                sb.append("</div>");
                                if (ej.getNota() != null && !ej.getNota().trim().isEmpty()) {
                                    sb.append("<div class='exercise-note'>💡 ").append(ej.getNota()).append("</div>");
                                }
                                sb.append("</div>");
                            }
                        }
                        sb.append("</div>");
                    }
                }
                sb.append("</div>");
            }
        }

        sb.append("</div>");
        sb.append("<div class='footer'>");
        sb.append("Steel Body Gym • Tu plataforma integral de entrenamiento inteligente.<br>");
        sb.append("Recuerda calentar 5-10 minutos antes de cada sesión y mantenerte hidratado.");
        sb.append("</div></div></body></html>");
        return sb.toString();
    }

    public String construirMensaje(WorkoutPlan plan) {
        StringBuilder sb = new StringBuilder();
        sb.append("¡Hola! Aquí tienes tu plan de entrenamiento personalizado de 4 semanas diseñado por Steel Body Gym:\n\n");

        if (plan != null && plan.getPlan() != null && plan.getPlan().getSemanas() != null) {
            for (WorkoutPlan.Week semana : plan.getPlan().getSemanas()) {
                sb.append("=========================================\n");
                sb.append("SEMANA ").append(semana.getNumero()).append("\n");
                sb.append("=========================================\n");
                if (semana.getDias() != null) {
                    for (WorkoutPlan.Day dia : semana.getDias()) {
                        sb.append("\n• ").append(dia.getNombre()).append(":\n");
                        if (dia.getEjercicios() != null) {
                            for (WorkoutPlan.Exercise ejercicio : dia.getEjercicios()) {
                                sb.append("  - ").append(ejercicio.getNombre())
                                        .append(" (").append(ejercicio.getSeries())
                                        .append(" x ").append(ejercicio.getRepeticiones()).append(")");
                                if (ejercicio.getDescanso() != null && !ejercicio.getDescanso().trim().isEmpty()) {
                                    sb.append(" [Descanso: ").append(ejercicio.getDescanso().trim()).append("]");
                                }
                                if (ejercicio.getNota() != null && !ejercicio.getNota().trim().isEmpty()) {
                                    sb.append(" [Nota: ").append(ejercicio.getNota().trim()).append("]");
                                }
                                sb.append("\n");
                            }
                        }
                    }
                }
                sb.append("\n");
            }
        }

        sb.append("\n¡A darlo todo en cada repetición!\nEquipo Steel Body Gym.");
        return sb.toString();
    }

    public WorkoutPlan generarPlan(String email, FindDataPlanUserDTO findDataPlanUserDTO)
            throws JacksonException {
        // Método retrocompatible con FindDataPlanUserDTO
        UserProfile user = findByEmail(email);
        UserPreferencesEntity preferences = (user != null)
                ? userPreferencesCrudRepository.findByIdUser(user.getIdUser()).orElse(null)
                : null;
        List<UserMeasuresEntity> measures = (user != null)
                ? userMeasuresCrudRepository.findMeasuresHistoryByUserId(user.getIdUser())
                : List.of();

        String prompt = (user != null)
                ? construirPromptParaUsuario(user, preferences, measures)
                : String.format(PROMPT, "Socio", findDataPlanUserDTO.getAGE(), "No especificado", "1.70 m",
                        findDataPlanUserDTO.getWEIGHT() + " kg", "Normal", "Línea base",
                        findDataPlanUserDTO.getGOAL(), findDataPlanUserDTO.getLIMITATION());

        return ejecutarLlamadaGeminiConReintentos(email, prompt);
    }

    public WorkoutPlan ejecutarLlamadaGeminiConReintentos(String email, String prompt) {
        if (apiKey == null || apiKey.trim().isEmpty()) {
            log.info("API Key de Gemini no configurada. Se activará el motor adaptativo de contingencia para {}", email);
            return null;
        }
        if (java.time.Instant.now().isBefore(geminiCooldownUntil)) {
            log.info("Gemini en cooldown temporal tras error no recuperable previo. Usando motor heurístico inmediato para {}.", email);
            return null;
        }

        int maxRetries = 2;
        for (int i = 0; i < maxRetries; i++) {
            try {
                String rawResponse = enviarAGemini(prompt);
                return parsearRespuesta(rawResponse);
            } catch (Exception ex) {
                log.warn("Intento {} de {} fallido para {}: {}", (i + 1), maxRetries, email, ex.getMessage());
                String msg = ex.getMessage();
                if (msg != null && (msg.contains("403") || msg.contains("401") || msg.contains("404"))) {
                    geminiCooldownUntil = java.time.Instant.now().plus(Duration.ofMinutes(10));
                    log.error("Error no recuperable en llamada a Gemini ({}) para {}. Activando cooldown 10 min y pasando a motor adaptativo.", msg, email);
                    return null;
                }
                if (i == maxRetries - 1) {
                    log.error("Fallo definitivo al generar plan con IA tras {} intentos para {}", maxRetries, email);
                    return null;
                }
                try {
                    Thread.sleep(500);
                } catch (InterruptedException ie) {
                    Thread.currentThread().interrupt();
                    return null;
                }
            }
        }
        return null;
    }

    private String enviarAGemini(String prompt) throws Exception {
        String url = "https://generativelanguage.googleapis.com/v1beta/models/" + geminiModel + ":generateContent?key="
                + apiKey;

        // Construcción segura de JSON con Jackson (evita problemas de saltos de línea y caracteres especiales)
        Map<String, Object> textPart = Map.of("text", prompt);
        Map<String, Object> contentMap = Map.of("parts", List.of(textPart));
        Map<String, Object> generationConfig = Map.of(
                "response_mime_type", "application/json",
                "temperature", 0.3
        );
        Map<String, Object> payloadMap = Map.of(
                "contents", List.of(contentMap),
                "generationConfig", generationConfig
        );
        String requestBody = objectMapper.writeValueAsString(payloadMap);

        return restClient.post()
                .uri(url)
                .contentType(MediaType.APPLICATION_JSON)
                .body(requestBody)
                .retrieve()
                .body(String.class);
    }

    private WorkoutPlan parsearRespuesta(String jsonResponse) throws JacksonException {
        if (jsonResponse == null || jsonResponse.trim().isEmpty()) {
            throw new IllegalArgumentException("La respuesta de Gemini fue nula o vacía.");
        }

        JsonNode rootNode = objectMapper.readTree(jsonResponse);
        JsonNode candidates = rootNode.path("candidates");
        if (candidates.isMissingNode() || candidates.isEmpty()) {
            throw new IllegalArgumentException("Respuesta de Gemini sin candidatos válidos: " + jsonResponse);
        }

        String content = candidates.get(0)
                .path("content")
                .path("parts")
                .get(0)
                .path("text")
                .asString();

        // Limpieza de posibles bloques markdown que el modelo agregue
        String cleanedContent = content
                .replaceAll("(?i)```json", "")
                .replaceAll("```", "")
                .trim();

        int firstBrace = cleanedContent.indexOf('{');
        int lastBrace = cleanedContent.lastIndexOf('}');
        if (firstBrace != -1 && lastBrace != -1 && lastBrace > firstBrace) {
            cleanedContent = cleanedContent.substring(firstBrace, lastBrace + 1);
        }

        return objectMapper.readValue(cleanedContent, WorkoutPlan.class);
    }

    public WorkoutPlan generarPlanFallback(
            UserProfile user,
            UserPreferencesEntity preferences,
            List<UserMeasuresEntity> measures) {

        String goal = (preferences != null && preferences.getGoal() != null && !preferences.getGoal().isBlank())
                ? preferences.getGoal()
                : "Acondicionamiento Físico General";

        String limitations = (preferences != null && preferences.getLimitations() != null)
                ? preferences.getLimitations().toLowerCase()
                : "";

        boolean hasKneeIssue = limitations.contains("rodilla") || limitations.contains("patel") || limitations.contains("menisc");
        boolean hasShoulderIssue = limitations.contains("hombro") || limitations.contains("manguito") || limitations.contains("clavicul");
        boolean hasLumbarIssue = limitations.contains("lumbar") || limitations.contains("columna") || limitations.contains("hernia");

        WorkoutPlan plan = new WorkoutPlan();
        WorkoutPlan.PlanContainer container = new WorkoutPlan.PlanContainer();
        List<WorkoutPlan.Week> semanas = new ArrayList<>();

        for (int i = 1; i <= 4; i++) {
            WorkoutPlan.Week semana = new WorkoutPlan.Week();
            semana.setNumero(i);

            int baseSeries = (i == 4) ? 2 : (i == 3 ? 4 : 3);
            String repRango = (i == 3) ? "8-10" : (i == 4 ? "12-15" : "10-12");

            List<WorkoutPlan.Day> dias = new ArrayList<>();

            // Día 1: Pecho, Deltoides y Tríceps (Empuje)
            WorkoutPlan.Day d1 = new WorkoutPlan.Day();
            d1.setNombre("Día 1: Empuje (Pectoral, Hombros y Tríceps)");
            List<WorkoutPlan.Exercise> e1 = new ArrayList<>();
            e1.add(crearEjercicio(hasShoulderIssue ? "Press en banco plano con mancuernas agarre neutro" : "Press de banca plano con barra",
                    String.valueOf(baseSeries), repRango, "90 seg", hasShoulderIssue ? "Agarre neutro para proteger articulación glenohumeral" : "Controlar la fase excéntrica en 2 segundos"));
            e1.add(crearEjercicio(hasShoulderIssue ? "Press inclinado en máquina guiada" : "Press inclinado con mancuernas",
                    String.valueOf(baseSeries), repRango, "90 seg", "Mantener retracción escapular y rango seguro"));
            e1.add(crearEjercicio("Elevaciones laterales con mancuernas o polea",
                    String.valueOf(baseSeries), "12-15", "60 seg", "Codos ligeramente flexionados, sin balanceo lumbar"));
            e1.add(crearEjercicio("Extensiones de tríceps en polea alta con cuerda",
                    String.valueOf(baseSeries), "12-15", "60 seg", "Apertura final abajo para máxima contracción de tríceps"));
            d1.setEjercicios(e1);
            dias.add(d1);

            // Día 2: Espalda, Deltoides Posterior y Bíceps (Tracción)
            WorkoutPlan.Day d2 = new WorkoutPlan.Day();
            d2.setNombre("Día 2: Tracción (Dorsales, Espalda Media y Bíceps)");
            List<WorkoutPlan.Exercise> e2 = new ArrayList<>();
            e2.add(crearEjercicio("Jalón al pecho en polea con agarre prono abierto",
                    String.valueOf(baseSeries), repRango, "90 seg", "Llevar la barra al esternón sin hiperextender la espalda"));
            e2.add(crearEjercicio(hasLumbarIssue ? "Remo en polea baja con soporte en pecho" : "Remo con mancuerna a una mano apoyado en banco",
                    String.valueOf(baseSeries), repRango, "90 seg", hasLumbarIssue ? "Pecho firmemente apoyado para anular estrés lumbar" : "Espalda totalmente horizontal y neutra"));
            e2.add(crearEjercicio("Face Pulls en polea alta para salud de manguito rotador",
                    String.valueOf(baseSeries), "15", "60 seg", "Enfoque en deltoides posterior y rotadores externos"));
            e2.add(crearEjercicio("Curl de bíceps con barra Z o mancuernas alternas",
                    String.valueOf(baseSeries), "10-12", "60 seg", "Codos pegados al torso, contracción máxima arriba"));
            d2.setEjercicios(e2);
            dias.add(d2);

            // Día 3: Piernas, Glúteos y Abdomen (Tren Inferior)
            WorkoutPlan.Day d3 = new WorkoutPlan.Day();
            d3.setNombre("Día 3: Tren Inferior y Core Funcional");
            List<WorkoutPlan.Exercise> e3 = new ArrayList<>();
            e3.add(crearEjercicio(hasKneeIssue ? "Prensa a 45° con rango controlado (hasta 90°)" : "Sentadilla en multipower o sentadilla goblet",
                    String.valueOf(baseSeries), repRango, "2 min", hasKneeIssue ? "Atención: rango protegido de rodilla sin bloqueo articular al final" : "Pies a anchura de hombros, talones bien firmes"));
            e3.add(crearEjercicio("Curl femoral en máquina tumbado o sentado",
                    String.valueOf(baseSeries), "12", "60 seg", "Foco en isquiosurales, movimiento controlado"));
            e3.add(crearEjercicio("Hip Thrust en máquina o con banco y mancuerna",
                    String.valueOf(baseSeries), "10-12", "90 seg", "Pausa de 1 segundo arriba apretando glúteos"));
            e3.add(crearEjercicio(hasLumbarIssue ? "Plancha isométrica abdominal frontal" : "Elevación de piernas colgado o en paralelas",
                    String.valueOf(baseSeries), hasLumbarIssue ? "30 seg" : "15", "45 seg", "Mantener core compactado y pelvis neutra"));
            d3.setEjercicios(e3);
            dias.add(d3);

            // Día 4: Full Body, Cardio Funcional & Movilidad
            WorkoutPlan.Day d4 = new WorkoutPlan.Day();
            d4.setNombre("Día 4: Recomposición Metabólica y Acondicionamiento");
            List<WorkoutPlan.Exercise> e4 = new ArrayList<>();
            e4.add(crearEjercicio("Paseo del granjero (Farmer Walk) con mancuernas",
                    String.valueOf(baseSeries), "40 pasos", "60 seg", "Excelente para agarre, trapecios y estabilidad del core"));
            e4.add(crearEjercicio(hasKneeIssue ? "Bicicleta estática con resistencia moderada" : "Remo ergómetro o intervalos en elíptica",
                    "1", "15 min", "Sin pausa", "Mantener zona 2 cardiovascular para optimización metabólica"));
            e4.add(crearEjercicio("Estiramientos activos y movilidad articular de cadera y hombros",
                    "1", "10 min", "Sin pausa", "Mejora del rango de movimiento y prevención de contracturas"));
            d4.setEjercicios(e4);
            dias.add(d4);

            semana.setDias(dias);
            semanas.add(semana);
        }

        container.setSemanas(semanas);
        plan.setPlan(container);
        log.info("Plan adaptativo de 4 semanas estructurado exitosamente (Objetivo: {}, Limitaciones evaluadas: {})",
                goal, limitations.isEmpty() ? "Ninguna" : limitations);
        return plan;
    }

    private WorkoutPlan.Exercise crearEjercicio(String nombre, String series, String reps, String descanso, String nota) {
        WorkoutPlan.Exercise ex = new WorkoutPlan.Exercise();
        ex.setNombre(nombre);
        ex.setSeries(series);
        ex.setRepeticiones(reps);
        ex.setDescanso(descanso);
        ex.setNota(nota);
        return ex;
    }
}
