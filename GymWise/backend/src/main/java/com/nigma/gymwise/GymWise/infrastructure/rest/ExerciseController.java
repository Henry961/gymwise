package com.nigma.gymwise.GymWise.infrastructure.rest;

import com.nigma.gymwise.GymWise.application.ExerciseService;
import com.nigma.gymwise.GymWise.domain.model.Exercise;
import org.springframework.web.bind.annotation.*;

import java.util.List;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.web.multipart.MultipartFile;
import java.io.IOException;

@RestController
@RequestMapping("/api/exercise")
public class ExerciseController {
    private final ExerciseService exerciseService;
    private final ObjectMapper objectMapper;

    public ExerciseController(ExerciseService exerciseService, ObjectMapper objectMapper) {
        this.exerciseService = exerciseService;
        this.objectMapper = objectMapper;
    }

    @PostMapping(value = "/save", consumes = org.springframework.http.MediaType.MULTIPART_FORM_DATA_VALUE)
    public Exercise save(@RequestPart("exercise") String exerciseJson,
                         @RequestPart(value = "image", required = false) MultipartFile imageFile,
                         @RequestPart(value = "video", required = false) MultipartFile videoFile) throws IOException {
        Exercise exercise = objectMapper.readValue(exerciseJson, Exercise.class);
        return exerciseService.save(exercise, imageFile, videoFile);
    }

    @GetMapping("/findById/{id}")
    public Exercise findById(@PathVariable Integer id) {
        return exerciseService.findById(id).orElse(null);
    }

    @GetMapping("/findAll")
    public List<Exercise> findAll() {
        return exerciseService.findAll();
    }

    @DeleteMapping("/deleteById/{id}")
    public void deleteById(@PathVariable Integer id) {
        exerciseService.deleteById(id);
    }

    @PutMapping("/update/{id}")
    public Exercise update(@PathVariable Integer id, @RequestBody Exercise entity) throws IOException {
        return exerciseService.save(entity, null, null); // using save as update
    }
}
