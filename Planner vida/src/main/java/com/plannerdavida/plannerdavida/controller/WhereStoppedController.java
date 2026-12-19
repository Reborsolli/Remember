package com.plannerdavida.plannerdavida.controller;

import com.plannerdavida.plannerdavida.entity.WhereStoppedState;
import com.plannerdavida.plannerdavida.repository.WhereStoppedStateRepository;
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
@RequestMapping("/api/where-stopped")
public class WhereStoppedController {
    private static final int MAX_NOTE_LENGTH = 280;

    private final WhereStoppedStateRepository repository;
    private final UserService users;
    private final Clock clock;

    public WhereStoppedController(
            WhereStoppedStateRepository repository,
            UserService users,
            Clock clock
    ) {
        this.repository = repository;
        this.users = users;
        this.clock = clock;
    }

    @GetMapping
    public WhereStoppedResponse get() {
        Long userId = users.defaultUser().getId();
        return repository.findById(userId)
                .map(WhereStoppedController::toResponse)
                .orElseGet(() -> new WhereStoppedResponse(null, null));
    }

    @PutMapping
    public WhereStoppedResponse save(@RequestBody WhereStoppedRequest request) {
        String note = request == null || request.noteText() == null ? "" : request.noteText().trim();
        if (note.isBlank() || note.length() > MAX_NOTE_LENGTH) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Enter a note of 1 to 280 characters");
        }

        Long userId = users.defaultUser().getId();
        WhereStoppedState state = repository.findById(userId).orElseGet(WhereStoppedState::new);
        state.setUserId(userId);
        state.setNoteText(note);
        state.setRecordedAt(Instant.now(clock));
        return toResponse(repository.save(state));
    }

    private static WhereStoppedResponse toResponse(WhereStoppedState state) {
        return new WhereStoppedResponse(state.getNoteText(), state.getRecordedAt());
    }

    public record WhereStoppedRequest(String noteText) {}
    public record WhereStoppedResponse(String noteText, Instant recordedAt) {}
}
