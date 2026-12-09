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
        final Integer id = exerciseMachine.getPkIdMch();
        final boolean isUpdate = (id != null && id > 0);

        if (isUpdate) {
            if (image != null && !image.isEmpty()) {
                exerciseMachine.setUrlImg(uploadFile.upload(image));
            }
            if (video != null && !video.isEmpty()) {
                exerciseMachine.setUrlVideo(uploadFile.uploadVideo(video));
            }
        } else {
            if (image != null && !image.isEmpty()) {
                exerciseMachine.setUrlImg(uploadFile.upload(image));
            } else {
                exerciseMachine.setUrlImg(uploadFile.upload(null));
            }
            if (video != null && !video.isEmpty()) {
                exerciseMachine.setUrlVideo(uploadFile.uploadVideo(video));
            }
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
