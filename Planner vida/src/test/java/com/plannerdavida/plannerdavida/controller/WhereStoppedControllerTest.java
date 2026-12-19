package com.plannerdavida.plannerdavida.controller;

import com.plannerdavida.plannerdavida.entity.User;
import com.plannerdavida.plannerdavida.entity.WhereStoppedState;
import com.plannerdavida.plannerdavida.repository.WhereStoppedStateRepository;
import com.plannerdavida.plannerdavida.service.UserService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.web.server.ResponseStatusException;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

class WhereStoppedControllerTest {
    private final WhereStoppedStateRepository repository = mock(WhereStoppedStateRepository.class);
    private final UserService users = mock(UserService.class);
    private final User currentUser = mock(User.class);
    private final WhereStoppedController controller = new WhereStoppedController(
            repository,
            users,
            Clock.fixed(Instant.parse("2026-12-18T12:30:00Z"), ZoneOffset.UTC)
    );

    @BeforeEach
    void setUp() {
        when(users.defaultUser()).thenReturn(currentUser);
        when(currentUser.getId()).thenReturn(12L);
    }

    @Test
    void returnsEmptyStateWhenNoResumeNoteExists() {
        when(repository.findById(12L)).thenReturn(Optional.empty());

        var response = controller.get();

        assertEquals(null, response.noteText());
        assertEquals(null, response.recordedAt());
    }

    @Test
    void savesOnlyTheLatestTrimmedNoteForTheAuthenticatedUser() {
        when(repository.findById(12L)).thenReturn(Optional.empty());
        when(repository.save(any(WhereStoppedState.class))).thenAnswer(invocation -> invocation.getArgument(0));

        var response = controller.save(new WhereStoppedController.WhereStoppedRequest("  Organizando a mesa  "));

        var saved = org.mockito.ArgumentCaptor.forClass(WhereStoppedState.class);
        verify(repository).save(saved.capture());
        assertEquals(12L, saved.getValue().getUserId());
        assertEquals("Organizando a mesa", response.noteText());
        assertEquals(Instant.parse("2026-12-18T12:30:00Z"), response.recordedAt());
    }

    @Test
    void rejectsBlankOrOversizedNotesWithoutSaving() {
        assertThrows(ResponseStatusException.class, () ->
                controller.save(new WhereStoppedController.WhereStoppedRequest("   ")));
        assertThrows(ResponseStatusException.class, () ->
                controller.save(new WhereStoppedController.WhereStoppedRequest("x".repeat(281))));

        verify(repository, never()).save(any());
    }
}
