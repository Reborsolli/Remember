package com.plannerdavida.plannerdavida.controller;

import com.plannerdavida.plannerdavida.entity.Medication;
import com.plannerdavida.plannerdavida.entity.MedicationTaken;
import com.plannerdavida.plannerdavida.entity.User;
import com.plannerdavida.plannerdavida.repository.MedicationRepository;
import com.plannerdavida.plannerdavida.repository.MedicationTakenRepository;
import com.plannerdavida.plannerdavida.service.UserService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.web.server.ResponseStatusException;

import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class MedicationControllerTest {
    private final MedicationRepository medications = mock(MedicationRepository.class);
    private final MedicationTakenRepository taken = mock(MedicationTakenRepository.class);
    private final UserService users = mock(UserService.class);
    private final User currentUser = mock(User.class);
    private final MedicationController controller = new MedicationController(medications, taken, users);

    @BeforeEach
    void setUp() {
        when(users.defaultUser()).thenReturn(currentUser);
        when(currentUser.getId()).thenReturn(9L);
    }

    @Test
    void reportsDailyMarksOnlyWithinMedicationScheduleDates() {
        LocalDate from = LocalDate.of(2026, 3, 1);
        LocalDate to = LocalDate.of(2026, 3, 4);
        LocalDate medicationStart = LocalDate.of(2026, 3, 2);
        LocalDate medicationEnd = LocalDate.of(2026, 3, 3);
        Medication medication = mock(Medication.class);
        when(medication.getId()).thenReturn(17L);
        when(medication.getName()).thenReturn("Medication");
        when(medication.getDosage()).thenReturn("10 mg");
        when(medication.getQuantity()).thenReturn("1 comprimido");
        when(medication.getTime()).thenReturn(LocalTime.of(8, 0));
        when(medication.getStartDate()).thenReturn(medicationStart);
        when(medication.getEndDate()).thenReturn(medicationEnd);
        when(medications.findByUserIdAndActiveTrueOrderByTimeAsc(9L)).thenReturn(List.of(medication));

        MedicationTaken mark = new MedicationTaken();
        mark.setMedication(medication);
        mark.setTakenDate(medicationStart);
        when(taken.findByMedicationUserIdAndTakenDateBetween(9L, from, to)).thenReturn(List.of(mark));

        var report = controller.report(from, to);

        assertEquals(2, report.entries().size());
        assertEquals(medicationStart, report.entries().get(0).date());
        assertTrue(report.entries().get(0).taken());
        assertEquals(medicationEnd, report.entries().get(1).date());
        assertFalse(report.entries().get(1).taken());
    }

    @Test
    void rejectsInvalidOrOverlyLongDateRanges() {
        ResponseStatusException reversed = assertThrows(
                ResponseStatusException.class,
                () -> controller.report(LocalDate.of(2026, 3, 2), LocalDate.of(2026, 3, 1))
        );
        assertEquals(400, reversed.getStatusCode().value());

        ResponseStatusException tooLong = assertThrows(
                ResponseStatusException.class,
                () -> controller.report(LocalDate.of(2026, 1, 1), LocalDate.of(2027, 1, 2))
        );
        assertEquals(400, tooLong.getStatusCode().value());
    }
}
