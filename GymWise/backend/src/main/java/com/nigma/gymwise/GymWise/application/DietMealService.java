package com.nigma.gymwise.GymWise.application;

import com.nigma.gymwise.GymWise.domain.model.DietMeal;
import com.nigma.gymwise.GymWise.domain.port.IDietMealRepository;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.Optional;

@Service
public class DietMealService {

    @Autowired
    private IDietMealRepository repository;

    public DietMeal create(DietMeal dietMeal) {
        validateAndNormalizeMeal(dietMeal);
        return repository.save(dietMeal);
    }

    public Optional<DietMeal> getById(Integer id) {
        return repository.findById(id);
    }

    public List<DietMeal> getAll() {
        return repository.findAll();
    }

    public void delete(Integer id) {
        repository.deleteById(id);
    }

    public DietMeal update(Integer id, DietMeal newDietMeal) {
        validateAndNormalizeMeal(newDietMeal);
        Optional<DietMeal> opt = repository.findById(id);
        if (opt.isPresent()) {
            newDietMeal.setId(id);
            return repository.save(newDietMeal);
        } else {
            throw new java.util.NoSuchElementException("Comida del plan nutricional no encontrada.");
        }
    }

    private void validateAndNormalizeMeal(DietMeal meal) {
        if (meal == null || meal.getDietPlanId() == null) {
            throw new IllegalArgumentException("El plan nutricional asociado es obligatorio.");
        }
        if (meal.getMealType() == null || meal.getMealType().isBlank()) {
            throw new IllegalArgumentException("El tipo de comida es obligatorio.");
        }
        meal.setMealType(meal.getMealType().trim());
        if (meal.getName() == null || meal.getName().isBlank()) {
            throw new IllegalArgumentException("El nombre del alimento o comida es obligatorio.");
        }
        meal.setName(meal.getName().trim());
        if (meal.getCalories() != null && meal.getCalories() < 0) {
            throw new IllegalArgumentException("Las calorías no pueden ser negativas.");
        }
        if ((meal.getProtein() != null && meal.getProtein() < 0)
                || (meal.getCarbs() != null && meal.getCarbs() < 0)
                || (meal.getFat() != null && meal.getFat() < 0)) {
            throw new IllegalArgumentException("Los macronutrientes no pueden ser negativos.");
        }
    }
}
