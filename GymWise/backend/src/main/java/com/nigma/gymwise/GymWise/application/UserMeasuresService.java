package com.nigma.gymwise.GymWise.application;

import com.nigma.gymwise.GymWise.domain.model.UserMeasuresBody;
import com.nigma.gymwise.GymWise.domain.port.IUserMeasuresRepository;

import java.util.List;

public class UserMeasuresService {

    private final IUserMeasuresRepository iUserMeasuresRepository;

    public UserMeasuresService(IUserMeasuresRepository iUserMeasuresRepository) {
        this.iUserMeasuresRepository = iUserMeasuresRepository;
    }

    public void save(UserMeasuresBody userMeasuresBody) {
        iUserMeasuresRepository.save(userMeasuresBody);
    }

    public List<UserMeasuresBody> findAll(){
        return iUserMeasuresRepository.findAll();
    }

    public java.util.Optional<UserMeasuresBody> findById(Integer id) {
        return iUserMeasuresRepository.findById(id);
    }

    public void deleteById(Integer id){
        iUserMeasuresRepository.deleteById(id);
    }

}
