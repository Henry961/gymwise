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
        if (userMeasuresBody == null || userMeasuresBody.getIdUser() == null) {
            throw new IllegalArgumentException("El usuario de las medidas corporales es obligatorio.");
        }
        validatePositive(userMeasuresBody.getWeight(), "El peso", 20.0, 400.0);
        validatePositive(userMeasuresBody.getHeight(), "La estatura", 0.5, 300.0);
        validatePositive(userMeasuresBody.getNeck(), "El cuello", 15.0, 100.0);
        validatePositive(userMeasuresBody.getLeftArm(), "El brazo izquierdo", 10.0, 100.0);
        validatePositive(userMeasuresBody.getRightArm(), "El brazo derecho", 10.0, 100.0);
        validatePositive(userMeasuresBody.getChest(), "El pecho", 20.0, 250.0);
        validatePositive(userMeasuresBody.getWaist(), "La cintura", 20.0, 250.0);
        validatePositive(userMeasuresBody.getLeftThigh(), "El muslo izquierdo", 15.0, 150.0);
        validatePositive(userMeasuresBody.getRightThigh(), "El muslo derecho", 15.0, 150.0);
        validatePositive(userMeasuresBody.getLeftCalf(), "La pantorrilla izquierda", 15.0, 100.0);
        validatePositive(userMeasuresBody.getRightCalf(), "La pantorrilla derecha", 15.0, 100.0);
        validatePositive(userMeasuresBody.getHip(), "La cadera", 20.0, 250.0);
        iUserMeasuresRepository.save(userMeasuresBody);
    }

    private void validatePositive(java.math.BigDecimal value, String label, double min, double max) {
        if (value == null) return;
        double d = value.doubleValue();
        if (d < min || d > max) {
            throw new IllegalArgumentException(label + " debe estar entre " + min + " y " + max + ".");
        }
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
