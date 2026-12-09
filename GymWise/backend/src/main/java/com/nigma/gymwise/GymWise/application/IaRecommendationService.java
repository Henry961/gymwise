package com.nigma.gymwise.GymWise.application;

import com.nigma.gymwise.GymWise.domain.model.IaRecommendation;
import com.nigma.gymwise.GymWise.domain.port.IIaRecommendationRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Optional;

@Service
public class IaRecommendationService {

    private final IIaRecommendationRepository iIaRecommendationRepository;

    public IaRecommendationService(IIaRecommendationRepository iIaRecommendationRepository) {
        this.iIaRecommendationRepository = iIaRecommendationRepository;
    }

    @Transactional
    public void save(IaRecommendation iaRecommendation) {
        iIaRecommendationRepository.save(iaRecommendation);
    }

    @Transactional(readOnly = true)
    public Optional<IaRecommendation> findById(Integer id) {
        return iIaRecommendationRepository.findById(id);
    }

    @Transactional(readOnly = true)
    public List<IaRecommendation> findAll() {
        return iIaRecommendationRepository.findAll();
    }

    @Transactional(readOnly = true)
    public List<IaRecommendation> findByUserId(Integer userId) {
        return iIaRecommendationRepository.findByUserId(userId);
    }

    @Transactional
    public void deleteById(Integer id) {
        iIaRecommendationRepository.deleteById(id);
    }

}
