package com.nigma.gymwise.GymWise.infrastructure.rest;

import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import jakarta.validation.Valid;

import com.nigma.gymwise.GymWise.infrastructure.dto.JWTClient;
import com.nigma.gymwise.GymWise.infrastructure.dto.UserDTO;
import com.nigma.gymwise.GymWise.infrastructure.jwt.JWTGenerator;

import com.nigma.gymwise.GymWise.application.UserService;
import com.nigma.gymwise.GymWise.domain.model.UserProfile;

@Slf4j
@RestController
@RequestMapping("/api/security")
public class LoginController {

    private final AuthenticationManager authenticationManager;
    private final JWTGenerator jwtGenerator;
    private final UserService userService;

    public LoginController(AuthenticationManager authenticationManager, JWTGenerator jwtGenerator, UserService userService) {
        this.authenticationManager = authenticationManager;
        this.jwtGenerator = jwtGenerator;
        this.userService = userService;
    }

    @PostMapping("/login")
    public ResponseEntity<JWTClient> login(@Valid @RequestBody UserDTO userDTO) {
        Authentication authentication = authenticationManager.authenticate(
                new UsernamePasswordAuthenticationToken(userDTO.username(), userDTO.password()));

        SecurityContextHolder.getContext().setAuthentication(authentication);

        UserProfile userProfile = userService.findByEmailOrDocument(userDTO.username());
        String name = userProfile != null ? userProfile.getNameUser() + " " + userProfile.getLastName() : "User";
        String urlImg = (userProfile != null && userProfile.getUrlImg() != null) ? userProfile.getUrlImg() : "";
        String userIdentifier = userProfile != null ? userProfile.getEmail() : userDTO.username();

        Integer userId = userProfile != null ? userProfile.getIdUser() : null;
        String token = jwtGenerator.getToken(userIdentifier, name, urlImg, userId);

        JWTClient jwtClient = new JWTClient(token);

        return new ResponseEntity<>(jwtClient, HttpStatus.OK);
    }
}
