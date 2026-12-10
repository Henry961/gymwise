package com.nigma.gymwise.GymWise.application;

import com.nigma.gymwise.GymWise.domain.model.Feedback;
import com.nigma.gymwise.GymWise.domain.port.IFeedbackRepository;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.Optional;

@Service
public class FeedbackService {
    private final IFeedbackRepository repository;

    public FeedbackService(IFeedbackRepository repository) {
        this.repository = repository;
    }

    public Feedback save(Feedback feedback) {
        if (feedback == null || feedback.getUserId() == null) {
            throw new IllegalArgumentException("El usuario del comentario es obligatorio.");
        }
        if (feedback.getRating() == null || feedback.getRating() < 1 || feedback.getRating() > 5) {
            throw new IllegalArgumentException("La calificación debe estar entre 1 y 5 estrellas.");
        }
        if (feedback.getComments() == null || feedback.getComments().trim().length() < 3) {
            throw new IllegalArgumentException("El comentario debe tener al menos 3 caracteres.");
        }
        feedback.setComments(feedback.getComments().trim());
        if (feedback.getFeedbackDate() == null) {
            feedback.setFeedbackDate(java.time.LocalDateTime.now(java.time.ZoneId.of("America/Bogota")));
        }
        return repository.save(feedback);
    }

    public Optional<Feedback> findById(Integer id) {
        return repository.findById(id);
    }

    public List<Feedback> findAll() {
        return repository.findAll();
    }

    public void deleteById(Integer id) {
        repository.deleteById(id);
    }
}
