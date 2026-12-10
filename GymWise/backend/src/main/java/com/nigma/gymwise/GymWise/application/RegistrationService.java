package com.nigma.gymwise.GymWise.application;

import com.nigma.gymwise.GymWise.domain.model.UserProfile;
import com.nigma.gymwise.GymWise.domain.port.IUserRepository;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.transaction.annotation.Transactional;

public class RegistrationService {

    private final IUserRepository iUserRepository;
    private final BCryptPasswordEncoder passwordEncoder;
    private final UploadFile uploadFile;

    public RegistrationService(IUserRepository iUserRepository, BCryptPasswordEncoder passwordEncoder, UploadFile uploadFile) {
        this.iUserRepository = iUserRepository;
        this.passwordEncoder = passwordEncoder;
        this.uploadFile = uploadFile;
    }

    @Transactional
    public UserProfile register(UserProfile userProfile, org.springframework.web.multipart.MultipartFile multipartFile) throws java.io.IOException {
        if (userProfile != null) {
            userProfile.setIdUser(null);
        }
        UserService.validateAndPrepareProfile(userProfile, iUserRepository, true);

        if (multipartFile != null && !multipartFile.isEmpty()) {
            userProfile.setUrlImg(uploadFile.upload(multipartFile));
        } else if (userProfile.getUrlImg() == null || userProfile.getUrlImg().isEmpty()) {
            if ("Masculino".equalsIgnoreCase(userProfile.getGender())) {
                userProfile.setUrlImg("https://res.cloudinary.com/zdf9yijx/image/upload/v1790989821/icono_hombre.jpg");
            } else if ("Femenino".equalsIgnoreCase(userProfile.getGender())) {
                userProfile.setUrlImg("https://res.cloudinary.com/zdf9yijx/image/upload/v1790989887/icono_mujer.jpg");
            }
        }
        // Prevent horizontal/vertical privilege escalation on public self-registration
        userProfile.setIdRol(3);
        userProfile.setPasswordUser(passwordEncoder.encode(userProfile.getPasswordUser()));
        return iUserRepository.save(userProfile);
    }

}
