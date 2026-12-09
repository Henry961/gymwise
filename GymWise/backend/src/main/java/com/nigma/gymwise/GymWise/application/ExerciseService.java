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
        final Integer id = exercise.getId();
        final boolean isUpdate = (id != null && id > 0);

        if (isUpdate) {
            if (image != null) {
                exercise.setUrlImg(uploadFile.upload(image));
            }
            if (video != null) {
                exercise.setUrlVideo(uploadFile.uploadVideo(video));
            }
        } else {
            if (image != null) {
                exercise.setUrlImg(uploadFile.upload(image));
            }
            if (video != null) {
                exercise.setUrlVideo(uploadFile.uploadVideo(video));
            }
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
