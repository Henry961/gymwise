package com.nigma.gymwise.GymWise.infrastructure.adapter.Impl;

import com.nigma.gymwise.GymWise.domain.model.UserProfile;
import com.nigma.gymwise.GymWise.domain.port.IUserRepository;
import com.nigma.gymwise.GymWise.infrastructure.adapter.IUserCrudRepository;
import com.nigma.gymwise.GymWise.infrastructure.entity.UserProfileEntity;
import com.nigma.gymwise.GymWise.infrastructure.mapper.IUserProfileMapper;

import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.stream.Collectors;

@Repository
public class UserCrudRepositoryImpl implements IUserRepository {

    private final IUserCrudRepository iUserCrudRepository;
    private final IUserProfileMapper iUserProfileMapper;

    public UserCrudRepositoryImpl(IUserCrudRepository iUserCrudRepository, IUserProfileMapper iUserProfileMapper) {
        this.iUserCrudRepository = iUserCrudRepository;
        this.iUserProfileMapper = iUserProfileMapper;
    }

    @Override
    public UserProfile save(UserProfile userProfile) {
        return iUserProfileMapper.toUser(iUserCrudRepository.save(iUserProfileMapper.toUserEntity(userProfile)));
    }

    @Override
    public List<UserProfile> findByEmail(String email) {
        return iUserCrudRepository.findByEmail(email).stream().map(iUserProfileMapper::toUser).collect(Collectors.toList());
    }

    @Override
    public List<UserProfile> findByPhoneNumber(String phoneNumber) {
        return iUserCrudRepository.findByPhoneNumber(phoneNumber).stream().map(iUserProfileMapper::toUser).collect(Collectors.toList());
    }

    @Override
    public UserProfile findById(Integer id) {
        return iUserCrudRepository.findById(id).map(iUserProfileMapper::toUser).orElse(null);
    }

    @Override
    public void deleteById(Integer id) {
        iUserCrudRepository.deleteById(id);
    }

    @Override
    public List<UserProfile> findAll() {
        List<UserProfileEntity> entities = (List<UserProfileEntity>) iUserCrudRepository.findAll();

        return entities.stream()
                .map(iUserProfileMapper::toUser)
                .collect(Collectors.toList());
    }

    @Override
    public List<UserProfile> findByNDocument(String nDocument) {
        return iUserCrudRepository.findByNDocument(nDocument).stream().map(iUserProfileMapper::toUser).collect(Collectors.toList());
    }

}
