package com.plannerdavida.plannerdavida.controller;

import com.plannerdavida.plannerdavida.entity.DailyEnergyEntry;
import com.plannerdavida.plannerdavida.repository.DailyEnergyEntryRepository;
import com.plannerdavida.plannerdavida.service.UserService;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.util.Set;

@RestController
@RequestMapping("/api/energy")
public class DailyEnergyController {
    private static final Set<String> ENERGY_LEVELS = Set.of("low", "medium", "high");

    private final DailyEnergyEntryRepository repository;
    private final UserService users;
    private final Clock clock;

    public DailyEnergyController(DailyEnergyEntryRepository repository, UserService users, Clock clock) {
        this.repository = repository;
        this.users = users;
        this.clock = clock;
    }

    @GetMapping
    public EnergyResponse get(@RequestParam LocalDate date) {
        Long userId = users.defaultUser().getId();
        return repository.findById(new DailyEnergyEntry.DailyEnergyId(userId, date))
                .map(DailyEnergyController::toResponse)
                .orElseGet(() -> new EnergyResponse(date, null, null));
    }

    @PutMapping
    public EnergyResponse save(@RequestBody EnergyRequest request) {
        if (request == null || request.date() == null || !ENERGY_LEVELS.contains(request.energyLevel())) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Choose low, medium, or high energy");
        }

        Long userId = users.defaultUser().getId();
        DailyEnergyEntry entry = new DailyEnergyEntry();
        entry.setUserId(userId);
        entry.setEntryDate(request.date());
        entry.setEnergyLevel(request.energyLevel());
        entry.setRecordedAt(Instant.now(clock));
        return toResponse(repository.save(entry));
    }

    private static EnergyResponse toResponse(DailyEnergyEntry entry) {
        return new EnergyResponse(entry.getEntryDate(), entry.getEnergyLevel(), entry.getRecordedAt());
    }

    public record EnergyRequest(LocalDate date, String energyLevel) {}
    public record EnergyResponse(LocalDate date, String energyLevel, Instant recordedAt) {}
}
