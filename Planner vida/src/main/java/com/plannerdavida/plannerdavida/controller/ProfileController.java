package com.plannerdavida.plannerdavida.controller;

import com.plannerdavida.plannerdavida.entity.User;
import com.plannerdavida.plannerdavida.repository.UserRepository;
import com.plannerdavida.plannerdavida.service.UserService;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

import java.time.LocalDate;

@RestController
@RequestMapping("/api/profile")
public class ProfileController {
    private final UserService users;
    private final UserRepository repository;

    public ProfileController(UserService users, UserRepository repository) {
        this.users = users;
        this.repository = repository;
    }

    @GetMapping
    public ProfileResponse getProfile() {
        return toResponse(users.defaultUser());
    }

    @PutMapping
    public ProfileResponse saveProfile(@RequestBody ProfileRequest request) {
        if (request == null) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Profile details are required");
        }

        String fullName = request.fullName() == null ? "" : request.fullName().trim();
        String diagnoses = request.diagnoses() == null ? "" : request.diagnoses().trim();
        if (fullName.length() < 2 || fullName.length() > 120) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Enter a full name of up to 120 characters");
        }
        if (diagnoses.length() > 2000) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Diagnoses must be 2000 characters or fewer");
        }
        if (request.dateOfBirth() != null && request.dateOfBirth().isAfter(LocalDate.now())) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Date of birth cannot be in the future");
        }

        User user = users.defaultUser();
        user.setName(fullName);
        user.setBirthDate(request.dateOfBirth());
        user.setDiagnoses(diagnoses);
        return toResponse(repository.save(user));
    }

    private ProfileResponse toResponse(User user) {
        return new ProfileResponse(user.getName(), user.getBirthDate(), user.getDiagnoses());
    }

    public record ProfileRequest(String fullName, LocalDate dateOfBirth, String diagnoses) {}

    public record ProfileResponse(String fullName, LocalDate dateOfBirth, String diagnoses) {}
}
