package com.nigma.gymwise.GymWise.application;

import com.nigma.gymwise.GymWise.domain.model.Exercise;
import com.nigma.gymwise.GymWise.domain.port.IExerciseRepository;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.Optional;

import org.springframework.web.multipart.MultipartFile;
import java.io.IOException;

@Service
public class ExerciseService {
    private final IExerciseRepository repository;
    private final UploadFile uploadFile;

    public ExerciseService(IExerciseRepository repository, UploadFile uploadFile) {
        this.repository = repository;
        this.uploadFile = uploadFile;
    }

    public Exercise save(Exercise exercise, MultipartFile image, MultipartFile video) throws IOException {
        if (exercise == null || exercise.getName() == null || exercise.getName().isBlank()) {
            throw new IllegalArgumentException("El nombre del ejercicio es obligatorio.");
        }
        String normalizedName = exercise.getName().trim();
        exercise.setName(normalizedName);
        if (exercise.getTargetMuscle() == null || exercise.getTargetMuscle().isBlank()) {
            throw new IllegalArgumentException("El grupo muscular objetivo es obligatorio.");
        }
        exercise.setTargetMuscle(exercise.getTargetMuscle().trim());

        final Integer id = exercise.getId();
        final boolean isUpdate = (id != null && id > 0);
        boolean duplicate = repository.findAll().stream()
                .anyMatch(existing -> existing.getName() != null
                        && existing.getName().trim().equalsIgnoreCase(normalizedName)
                        && (!isUpdate || !existing.getId().equals(id)));
        if (duplicate) {
            throw new IllegalArgumentException("Ya existe un ejercicio registrado con el nombre '" + normalizedName + "'.");
        }

        if (isUpdate) {
            Optional<Exercise> existingOpt = repository.findById(id);
            if (existingOpt.isEmpty()) {
                throw new IllegalArgumentException("El ejercicio que intentas actualizar no existe.");
            }
            Exercise existing = existingOpt.get();
            if (exercise.getUrlImg() == null || exercise.getUrlImg().isBlank()) {
                exercise.setUrlImg(existing.getUrlImg());
            }
            if (exercise.getUrlVideo() == null || exercise.getUrlVideo().isBlank()) {
                exercise.setUrlVideo(existing.getUrlVideo());
            }
        }

        if (image != null && !image.isEmpty()) {
            exercise.setUrlImg(uploadFile.upload(image));
        }
        if (video != null && !video.isEmpty()) {
            exercise.setUrlVideo(uploadFile.uploadVideo(video));
        }

        return repository.save(exercise);
    }

    public Optional<Exercise> findById(Integer id) {
        return repository.findById(id);
    }

    public List<Exercise> findAll() {
        return repository.findAll();
    }

    public void deleteById(Integer id) {
        repository.deleteById(id);
    }
}
