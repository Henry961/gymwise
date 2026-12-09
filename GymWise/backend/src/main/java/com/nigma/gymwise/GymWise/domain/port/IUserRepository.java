package com.nigma.gymwise.GymWise.domain.port;

import com.nigma.gymwise.GymWise.domain.model.UserProfile;

import java.util.List;

public interface IUserRepository {
    UserProfile save(UserProfile userProfile);
    List<UserProfile> findByEmail(String email);
    List<UserProfile> findByPhoneNumber(String phoneNumber);
    UserProfile findById(Integer id);
    void deleteById(Integer id);
    List<UserProfile> findAll();
    List<UserProfile> findByNDocument(String nDocument);
}
