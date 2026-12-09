package com.nigma.gymwise.GymWise.infrastructure.adapter.Impl;

import com.nigma.gymwise.GymWise.domain.model.IaRecommendation;
import com.nigma.gymwise.GymWise.domain.port.IIaRecommendationRepository;
import com.nigma.gymwise.GymWise.infrastructure.adapter.IIaRecommendationCrudRepository;
import com.nigma.gymwise.GymWise.infrastructure.entity.IaRecommendationEntity;
import com.nigma.gymwise.GymWise.infrastructure.mapper.IIaRecommendationMapper;

import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;
import java.util.stream.Collectors;

@Repository
public class IaRecommendationCrudRepositoryImpl implements IIaRecommendationRepository {

    private final IIaRecommendationCrudRepository iIaRecommendationCrudRepository;
    private final IIaRecommendationMapper iIaRecommendationMapper;

    public IaRecommendationCrudRepositoryImpl(IIaRecommendationCrudRepository iIaRecommendationCrudRepository, IIaRecommendationMapper iIaRecommendationMapper) {
        this.iIaRecommendationCrudRepository = iIaRecommendationCrudRepository;
        this.iIaRecommendationMapper = iIaRecommendationMapper;
    }

    @Override
    public void save(IaRecommendation iaRecommendation) {
        iIaRecommendationCrudRepository.save(iIaRecommendationMapper.toIaRecommendationEntity(iaRecommendation));
    }

    @Override
    public Optional<IaRecommendation> findById(Integer id) {
        return iIaRecommendationCrudRepository.findById(id).map(iIaRecommendationMapper::toIaRecommendation);
    }

    @Override
    public List<IaRecommendation> findAll() {
        List<IaRecommendationEntity> entities = (List<IaRecommendationEntity>) iIaRecommendationCrudRepository.findAll();
        return entities.stream().map(iIaRecommendationMapper::toIaRecommendation).collect(Collectors.toList());
    }

    @Override
    public List<IaRecommendation> findByUserId(Integer userId) {
        return iIaRecommendationCrudRepository.findByIdUserOrderByDateCreatedDesc(userId)
                .stream()
                .map(iIaRecommendationMapper::toIaRecommendation)
                .collect(Collectors.toList());
    }

    @Override
    public void deleteById(Integer id) {
        iIaRecommendationCrudRepository.deleteById(id);
    }
}
