package com.nigma.gymwise.GymWise.infrastructure.rest;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.nigma.gymwise.GymWise.application.UserService;
import com.nigma.gymwise.GymWise.domain.model.UserProfile;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.util.List;

@RestController
@RequestMapping("/api/user")
public class UserController {

    private final UserService userService;
    private final ObjectMapper objectMapper;

    public UserController(UserService userService, ObjectMapper objectMapper) {
        this.userService = userService;
        this.objectMapper = objectMapper;
    }

    @PostMapping(value = "/save", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public UserProfile save(@RequestPart("user") String userJson,
                            @RequestPart(value = "image", required = false) MultipartFile image) throws IOException {
        UserProfile userProfile = objectMapper.readValue(userJson, UserProfile.class);
        return userService.save(userProfile, image);
    }

    @GetMapping("/findById/{id}")
    public UserProfile findById(@PathVariable Integer id) {
        return userService.findById(id);
    }

    @GetMapping("/findAll")
    public List<UserProfile> findAll() {
        return userService.findAll();
    }

    @DeleteMapping("/deleteById/{id}")
    public void deleteById(@PathVariable Integer id) {
        userService.deleteById(id);
    }

    @PutMapping(value = "/update/{id}", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public UserProfile update(@PathVariable Integer id,
                              @RequestPart("user") String userJson,
                              @RequestPart(value = "image", required = false) MultipartFile image) throws IOException {
        UserProfile entity = objectMapper.readValue(userJson, UserProfile.class);
        if (entity.getIdUser() == null) {
            entity.setIdUser(id);
        }
        return userService.save(entity, image);
    }
}
