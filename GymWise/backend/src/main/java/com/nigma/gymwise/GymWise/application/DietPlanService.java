package com.nigma.gymwise.GymWise.application;

import com.nigma.gymwise.GymWise.domain.model.DietPlan;
import com.nigma.gymwise.GymWise.domain.port.IDietPlanRepository;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.Optional;

@Service
public class DietPlanService {
    private final IDietPlanRepository repository;

    public DietPlanService(IDietPlanRepository repository) {
        this.repository = repository;
    }

    public DietPlan save(DietPlan dietplan) {
        if (dietplan == null || dietplan.getUserId() == null) {
            throw new IllegalArgumentException("El socio del plan nutricional es obligatorio.");
        }
        if (dietplan.getCaloriesTarget() == null || dietplan.getCaloriesTarget() <= 0 || dietplan.getCaloriesTarget() > 15000) {
            throw new IllegalArgumentException("El objetivo calórico debe estar entre 1 y 15000 kcal.");
        }
        if (dietplan.getProteinTarget() != null && dietplan.getProteinTarget() < 0) {
            throw new IllegalArgumentException("El objetivo de proteína no puede ser negativo.");
        }
        if (dietplan.getFatTarget() != null && dietplan.getFatTarget() < 0) {
            throw new IllegalArgumentException("El objetivo de grasas no puede ser negativo.");
        }
        if (dietplan.getDateCreated() == null) {
            dietplan.setDateCreated(java.time.LocalDateTime.now(java.time.ZoneId.of("America/Bogota")));
        }
        return repository.save(dietplan);
    }

    public Optional<DietPlan> findById(Integer id) {
        return repository.findById(id);
    }

    public List<DietPlan> findAll() {
        return repository.findAll();
    }

    public void deleteById(Integer id) {
        repository.deleteById(id);
    }
}
