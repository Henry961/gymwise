package com.nigma.gymwise.GymWise.infrastructure.rest;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.nigma.gymwise.GymWise.application.ExerciseMachineService;
import com.nigma.gymwise.GymWise.domain.model.ExerciseMachine;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.util.List;

@RestController
@RequestMapping("/api/exercisemachine")
public class ExerciseMachineController {

    private final ExerciseMachineService exerciseMachineService;
    private final ObjectMapper objectMapper;

    public ExerciseMachineController(ExerciseMachineService exerciseMachineService, ObjectMapper objectMapper) {
        this.exerciseMachineService = exerciseMachineService;
        this.objectMapper = objectMapper;
    }

    @PostMapping(value = "/save", consumes = org.springframework.http.MediaType.MULTIPART_FORM_DATA_VALUE)
    public ExerciseMachine save(@RequestPart("machine") String machineJson,
                                @RequestPart(value = "image", required = false) MultipartFile imageFile,
                                @RequestPart(value = "video", required = false) MultipartFile videoFile) throws IOException {

        ExerciseMachine exerciseMachine = objectMapper.readValue(machineJson, ExerciseMachine.class);

        return exerciseMachineService.save(exerciseMachine, imageFile, videoFile);
    }

    @GetMapping("/findById/{id}")
    public ExerciseMachine findById(@PathVariable Integer id) {
        return exerciseMachineService.findById(id).orElse(null);
    }

    @GetMapping("/findAll")
    public List<ExerciseMachine> findAll() {
        return exerciseMachineService.findAll();
    }

    @DeleteMapping("/deleteById/{id}")
    public void deleteById(@PathVariable Integer id) {
        exerciseMachineService.deleteById(id);
    }

    @PutMapping("/update/{id}")
    public ExerciseMachine update(@PathVariable Integer id, @RequestBody ExerciseMachine entity) throws IOException {
        return exerciseMachineService.save(entity, null, null); // using save as update
    }
}
