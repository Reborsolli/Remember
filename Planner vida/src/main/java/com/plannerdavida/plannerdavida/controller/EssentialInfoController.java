package com.plannerdavida.plannerdavida.controller;

import com.plannerdavida.plannerdavida.entity.EssentialInfo;
import com.plannerdavida.plannerdavida.repository.EssentialInfoRepository;
import com.plannerdavida.plannerdavida.service.UserService;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

import java.time.Clock;
import java.time.Instant;

@RestController
@RequestMapping("/api/essential-info")
public class EssentialInfoController {
    private static final int MAX_TEXT_LENGTH = 4000;

    private final EssentialInfoRepository repository;
    private final UserService users;
    private final Clock clock;

    public EssentialInfoController(
            EssentialInfoRepository repository,
            UserService users,
            Clock clock
    ) {
        this.repository = repository;
        this.users = users;
        this.clock = clock;
    }

    @GetMapping
    public EssentialInfoResponse get() {
        Long userId = users.defaultUser().getId();
        return repository.findById(userId)
                .map(EssentialInfoController::toResponse)
                .orElseGet(() -> new EssentialInfoResponse("", "", "", "", "", "", null));
    }

    @PutMapping
    public EssentialInfoResponse save(@RequestBody EssentialInfoRequest request) {
        if (request == null) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Invalid essential information");
        }

        Long userId = users.defaultUser().getId();
        EssentialInfo info = repository.findById(userId).orElseGet(EssentialInfo::new);
        info.setUserId(userId);
        info.setImportantContacts(clean(request.importantContacts(), MAX_TEXT_LENGTH));
        info.setAllergies(clean(request.allergies(), MAX_TEXT_LENGTH));
        info.setBloodType(clean(request.bloodType(), 20));
        info.setContinuousMedications(clean(request.continuousMedications(), MAX_TEXT_LENGTH));
        info.setImportantLocations(clean(request.importantLocations(), MAX_TEXT_LENGTH));
        info.setEmergencyInstructions(clean(request.emergencyInstructions(), MAX_TEXT_LENGTH));
        info.setUpdatedAt(Instant.now(clock));
        return toResponse(repository.save(info));
    }

    private static String clean(String value, int maxLength) {
        String cleaned = value == null ? "" : value.trim();
        if (cleaned.length() > maxLength) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Essential information is too long");
        }
        return cleaned;
    }

    private static EssentialInfoResponse toResponse(EssentialInfo info) {
        return new EssentialInfoResponse(
                info.getImportantContacts(),
                info.getAllergies(),
                info.getBloodType(),
                info.getContinuousMedications(),
                info.getImportantLocations(),
                info.getEmergencyInstructions(),
                info.getUpdatedAt()
        );
    }

    public record EssentialInfoRequest(
            String importantContacts,
            String allergies,
            String bloodType,
            String continuousMedications,
            String importantLocations,
            String emergencyInstructions
    ) {}

    public record EssentialInfoResponse(
            String importantContacts,
            String allergies,
            String bloodType,
            String continuousMedications,
            String importantLocations,
            String emergencyInstructions,
            Instant updatedAt
    ) {}
}
