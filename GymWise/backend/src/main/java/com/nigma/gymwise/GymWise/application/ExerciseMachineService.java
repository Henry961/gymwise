package com.nigma.gymwise.GymWise.application;

import com.nigma.gymwise.GymWise.domain.model.ExerciseMachine;
import com.nigma.gymwise.GymWise.domain.port.IExerciseMachineRepository;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.util.List;
import java.util.Optional;

@Service
public class ExerciseMachineService {

    private final IExerciseMachineRepository repository;
    private final UploadFile uploadFile;

    public ExerciseMachineService(IExerciseMachineRepository repository, UploadFile uploadFile) {
        this.repository = repository;
        this.uploadFile = uploadFile;
    }

    public ExerciseMachine save(ExerciseMachine exerciseMachine, MultipartFile image, MultipartFile video) throws IOException {
        if (exerciseMachine == null || exerciseMachine.getEmName() == null || exerciseMachine.getEmName().isBlank()) {
            throw new IllegalArgumentException("El nombre de la máquina es obligatorio.");
        }
        String normalizedName = exerciseMachine.getEmName().trim();
        exerciseMachine.setEmName(normalizedName);
        if (exerciseMachine.getTargetMuscle() == null || exerciseMachine.getTargetMuscle().isBlank()) {
            throw new IllegalArgumentException("El grupo muscular de la máquina es obligatorio.");
        }
        exerciseMachine.setTargetMuscle(exerciseMachine.getTargetMuscle().trim());

        final Integer id = exerciseMachine.getPkIdMch();
        final boolean isUpdate = (id != null && id > 0);
        boolean duplicate = repository.findAll().stream()
                .anyMatch(existing -> existing.getEmName() != null
                        && existing.getEmName().trim().equalsIgnoreCase(normalizedName)
                        && (!isUpdate || !existing.getPkIdMch().equals(id)));
        if (duplicate) {
            throw new IllegalArgumentException("Ya existe una máquina registrada con el nombre '" + normalizedName + "'.");
        }

        if (isUpdate) {
            Optional<ExerciseMachine> existingOpt = repository.findById(id);
            if (existingOpt.isEmpty()) {
                throw new IllegalArgumentException("La máquina que intentas actualizar no existe.");
            }
            ExerciseMachine existing = existingOpt.get();
            if (exerciseMachine.getUrlImg() == null || exerciseMachine.getUrlImg().isBlank()) {
                exerciseMachine.setUrlImg(existing.getUrlImg());
            }
            if (exerciseMachine.getUrlVideo() == null || exerciseMachine.getUrlVideo().isBlank()) {
                exerciseMachine.setUrlVideo(existing.getUrlVideo());
            }
        }

        if (image != null && !image.isEmpty()) {
            exerciseMachine.setUrlImg(uploadFile.upload(image));
        } else if (!isUpdate && (exerciseMachine.getUrlImg() == null || exerciseMachine.getUrlImg().isBlank())) {
            exerciseMachine.setUrlImg(uploadFile.upload(null));
        }
        if (video != null && !video.isEmpty()) {
            exerciseMachine.setUrlVideo(uploadFile.uploadVideo(video));
        }

        return repository.save(exerciseMachine);
    }

    public Optional<ExerciseMachine> findById(Integer id) {
        return repository.findById(id);
    }

    public List<ExerciseMachine> findAll() {
        return repository.findAll();
    }

    public void deleteById(Integer id) {
        repository.deleteById(id);
    }
}
