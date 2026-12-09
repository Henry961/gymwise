package com.nigma.gymwise.GymWise.infrastructure.rest;

import com.nigma.gymwise.GymWise.application.UserMeasuresService;
import com.nigma.gymwise.GymWise.domain.model.UserMeasuresBody;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/userMeasures")
public class UserMeasuresController {

    private final UserMeasuresService userMeasuresService;

    public UserMeasuresController(UserMeasuresService userMeasuresService) {
        this.userMeasuresService = userMeasuresService;
    }

    @PostMapping("/save")
    public void save(@RequestBody UserMeasuresBody userMeasuresBody) {
        userMeasuresService.save(userMeasuresBody);
    }

    @GetMapping("/findAll")
    public List<UserMeasuresBody> findAll() {
        return userMeasuresService.findAll();
    }

    @GetMapping("/findById/{id}")
    public UserMeasuresBody findById(@PathVariable Integer id) {
        return userMeasuresService.findById(id).orElse(null);
    }

    @DeleteMapping("/deleteById/{id}")
    public void deleteById(@PathVariable Integer id) {
        userMeasuresService.deleteById(id);
    }


    @PutMapping("/update/{id}")
    public void update(@PathVariable Integer id, @RequestBody UserMeasuresBody entity) {
        userMeasuresService.save(entity); // using save as update
    }
}
