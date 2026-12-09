package com.nigma.gymwise.GymWise.infrastructure.rest;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.nigma.gymwise.GymWise.application.RegistrationService;
import com.nigma.gymwise.GymWise.domain.model.UserProfile;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.bind.annotation.RequestPart;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;

@RestController
@RequestMapping("/api/security")
public class RegistrationController {

    private final RegistrationService registrationService;
    private final ObjectMapper objectMapper;

    public RegistrationController(RegistrationService registrationService, ObjectMapper objectMapper) {
        this.registrationService = registrationService;
        this.objectMapper = objectMapper;
    }

    @PostMapping(value = "/register", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ResponseEntity<UserProfile> register(@RequestPart("user") String userJson,
                                                @RequestPart(value = "image", required = false) MultipartFile image) throws IOException {
        UserProfile userProfile = objectMapper.readValue(userJson, UserProfile.class);
        return new ResponseEntity<>(registrationService.register(userProfile, image), HttpStatus.CREATED);
    }

}
