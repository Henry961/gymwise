package com.nigma.gymwise.GymWise.infrastructure.rest;

import com.nigma.gymwise.GymWise.application.UserPreferencesService;
import com.nigma.gymwise.GymWise.domain.model.UserPreferences;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/userPreference")
public class UserPreferencesController {

    private final UserPreferencesService userPreferencesService;

    public UserPreferencesController(UserPreferencesService userPreferencesService) {
        this.userPreferencesService = userPreferencesService;
    }

    @PostMapping("/save")
    public void save(@RequestBody UserPreferences userPreferences) {
        userPreferencesService.save(userPreferences);
    }

    @GetMapping("/findAll")
    public List<UserPreferences> findAll() {
        return userPreferencesService.findAll();
    }

    @GetMapping("/findById/{id}")
    public UserPreferences findById(@PathVariable Integer id) {
        return userPreferencesService.findById(id).orElse(null);
    }

    @DeleteMapping("/deleteById/{id}")
    public void deleteById(@PathVariable Integer id) {
        userPreferencesService.deleteById(id);
    }


    @PutMapping("/update/{id}")
    public void update(@PathVariable Integer id, @RequestBody UserPreferences entity) {
        userPreferencesService.save(entity);
    }
}
