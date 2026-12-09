package com.nigma.gymwise.GymWise.infrastructure.rest;

import com.nigma.gymwise.GymWise.application.IaRecommendationService;
import com.nigma.gymwise.GymWise.application.UserService;
import com.nigma.gymwise.GymWise.domain.model.IaRecommendation;
import com.nigma.gymwise.GymWise.domain.model.UserProfile;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CompletableFuture;

@RestController
@RequestMapping("/api/iarecommendation")
public class IaRecommendationController {

    private final IaRecommendationService iaRecommendationService;
    private final UserService userService;

    public IaRecommendationController(
            IaRecommendationService iaRecommendationService,
            UserService userService) {
        this.iaRecommendationService = iaRecommendationService;
        this.userService = userService;
    }

    @PostMapping("/save")
    public void save(@RequestBody IaRecommendation iaRecommendation) {
        iaRecommendationService.save(iaRecommendation);
    }

    @GetMapping("/findById/{id}")
    public IaRecommendation findById(@PathVariable Integer id) {
        return iaRecommendationService.findById(id).orElse(null);
    }

    @GetMapping("/findAll")
    public List<IaRecommendation> findAll() {
        return iaRecommendationService.findAll();
    }

    @GetMapping("/user/{userId}")
    public List<IaRecommendation> findByUserId(@PathVariable Integer userId) {
        return iaRecommendationService.findByUserId(userId);
    }

    @DeleteMapping("/deleteById/{id}")
    public void deleteById(@PathVariable Integer id) {
        iaRecommendationService.deleteById(id);
    }

    @PutMapping("/update/{id}")
    public void update(@PathVariable Integer id, @RequestBody IaRecommendation entity) {
        iaRecommendationService.save(entity);
    }

    @PostMapping("/generate-plan/{userId}")
    public ResponseEntity<?> generatePlanForUser(@PathVariable Integer userId) {
        UserProfile user = userService.findById(userId);
        if (user == null) {
            Map<String, String> err = new HashMap<>();
            err.put("error", "Usuario #" + userId + " no encontrado.");
            return ResponseEntity.status(404).body(err);
        }

        try {
            UserService.WorkoutPlan plan = userService.generarYEnviarPlanParaUsuario(user.getEmail());
            if (plan == null) {
                Map<String, String> err = new HashMap<>();
                err.put("error", "No se pudo generar la rutina de entrenamiento con IA para " + user.getEmail());
                return ResponseEntity.badRequest().body(err);
            }
            return ResponseEntity.ok(plan);
        } catch (Exception ex) {
            Map<String, String> err = new HashMap<>();
            err.put("error", "Error generando rutina: " + ex.getMessage());
            return ResponseEntity.internalServerError().body(err);
        }
    }

    @PostMapping("/trigger-scheduled-batch")
    public ResponseEntity<?> triggerScheduledBatch() {
        CompletableFuture.runAsync(userService::notificacionEmail);
        Map<String, String> resp = new HashMap<>();
        resp.put("message", "Lote de generación automática de rutinas disparado en segundo plano.");
        return ResponseEntity.ok(resp);
    }
}
