package com.plannerdavida.plannerdavida.controller;

import com.plannerdavida.plannerdavida.entity.DailyEnergyEntry;
import com.plannerdavida.plannerdavida.entity.User;
import com.plannerdavida.plannerdavida.repository.DailyEnergyEntryRepository;
import com.plannerdavida.plannerdavida.service.UserService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.web.server.ResponseStatusException;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

class DailyEnergyControllerTest {
    private final DailyEnergyEntryRepository repository = mock(DailyEnergyEntryRepository.class);
    private final UserService users = mock(UserService.class);
    private final User currentUser = mock(User.class);
    private final DailyEnergyController controller = new DailyEnergyController(
            repository,
            users,
            Clock.fixed(Instant.parse("2026-12-19T12:30:00Z"), ZoneOffset.UTC)
    );

    @BeforeEach
    void setUp() {
        when(users.defaultUser()).thenReturn(currentUser);
        when(currentUser.getId()).thenReturn(12L);
    }

    @Test
    void returnsEmptyEnergyForTheRequestedDate() {
        LocalDate date = LocalDate.parse("2026-12-19");
        when(repository.findById(new DailyEnergyEntry.DailyEnergyId(12L, date))).thenReturn(Optional.empty());

        var response = controller.get(date);

        assertEquals(date, response.date());
        assertEquals(null, response.energyLevel());
    }

    @Test
    void savesEnergyForTheAuthenticatedUserAndDate() {
        when(repository.save(any(DailyEnergyEntry.class))).thenAnswer(invocation -> invocation.getArgument(0));
        LocalDate date = LocalDate.parse("2026-12-19");

        var response = controller.save(new DailyEnergyController.EnergyRequest(date, "low"));

        var saved = org.mockito.ArgumentCaptor.forClass(DailyEnergyEntry.class);
        verify(repository).save(saved.capture());
        assertEquals(12L, saved.getValue().getUserId());
        assertEquals(date, saved.getValue().getEntryDate());
        assertEquals("low", response.energyLevel());
        assertEquals(Instant.parse("2026-12-19T12:30:00Z"), response.recordedAt());
    }

    @Test
    void rejectsUnsupportedEnergyLevelsWithoutSaving() {
        assertThrows(ResponseStatusException.class, () ->
                controller.save(new DailyEnergyController.EnergyRequest(LocalDate.now(), "exhausted")));
        verify(repository, never()).save(any());
    }
}
