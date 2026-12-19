package com.plannerdavida.plannerdavida.service;

import com.plannerdavida.plannerdavida.repository.DailyEnergyEntryRepository;
import com.plannerdavida.plannerdavida.repository.EmergencyContactSettingsRepository;
import com.plannerdavida.plannerdavida.repository.HabitCompletionRepository;
import com.plannerdavida.plannerdavida.repository.HabitRepository;
import com.plannerdavida.plannerdavida.repository.MedicationRepository;
import com.plannerdavida.plannerdavida.repository.MedicationTakenRepository;
import com.plannerdavida.plannerdavida.repository.MoodEntryRepository;
import com.plannerdavida.plannerdavida.repository.PlannerEventRepository;
import org.junit.jupiter.api.Test;
import org.springframework.web.server.ResponseStatusException;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.*;

class WeeklySummaryServiceTest {
    private final MoodEntryRepository moods = mock(MoodEntryRepository.class);
    private final DailyEnergyEntryRepository energy = mock(DailyEnergyEntryRepository.class);
    private final MedicationRepository medications = mock(MedicationRepository.class);
    private final MedicationTakenRepository medicationTaken = mock(MedicationTakenRepository.class);
    private final HabitRepository habits = mock(HabitRepository.class);
    private final HabitCompletionRepository habitCompletions = mock(HabitCompletionRepository.class);
    private final PlannerEventRepository events = mock(PlannerEventRepository.class);
    private final EmergencyContactSettingsRepository contacts = mock(EmergencyContactSettingsRepository.class);
    private final WeeklySummaryService service = new WeeklySummaryService(
            moods,
            energy,
            medications,
            medicationTaken,
            habits,
            habitCompletions,
            events,
            contacts,
            Clock.fixed(Instant.parse("2026-12-19T12:00:00Z"), ZoneOffset.UTC)
    );

    @Test
    void buildsAConsolidatedSevenDaySummaryForTheRequestedUser() {
        LocalDate from = LocalDate.parse("2026-12-13");
        LocalDate to = LocalDate.parse("2026-12-19");
        when(contacts.findByUserId(12L)).thenReturn(Optional.empty());
        when(moods.findByUserIdOrderByRecordedAtDesc(12L)).thenReturn(List.of());
        when(energy.findAllByUserIdAndEntryDateBetweenOrderByEntryDateAsc(12L, from, to)).thenReturn(List.of());
        when(medications.findByUserIdAndActiveTrueOrderByTimeAsc(12L)).thenReturn(List.of());
        when(medicationTaken.findByMedicationUserIdAndTakenDateBetween(12L, from, to)).thenReturn(List.of());
        when(habits.findByUserIdAndActiveTrueOrderByIdAsc(12L)).thenReturn(List.of());
        when(habitCompletions.findByCompletionDateBetween(from, to, 12L)).thenReturn(List.of());
        when(events.findByUserIdAndEventDateBetweenOrderByEventDateAscStartTimeAsc(12L, from, to)).thenReturn(List.of());

        var result = service.summarize(12L, from, to);

        assertEquals(from, result.from());
        assertEquals(to, result.to());
        assertEquals(from, result.medications().from());
        assertEquals(List.of(), result.energy());
        verify(events).findByUserIdAndEventDateBetweenOrderByEventDateAscStartTimeAsc(12L, from, to);
    }

    @Test
    void rejectsPeriodsThatAreNotExactlySevenDays() {
        LocalDate from = LocalDate.parse("2026-12-12");
        LocalDate to = LocalDate.parse("2026-12-19");

        assertThrows(ResponseStatusException.class, () -> service.summarize(12L, from, to));
        verifyNoInteractions(moods, energy, medications, medicationTaken, habits, habitCompletions, events);
    }
}
