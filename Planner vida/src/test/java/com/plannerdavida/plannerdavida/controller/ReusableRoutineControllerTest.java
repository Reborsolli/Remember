package com.plannerdavida.plannerdavida.controller;

import com.plannerdavida.plannerdavida.entity.ReusableRoutine;
import com.plannerdavida.plannerdavida.entity.RoutineStep;
import com.plannerdavida.plannerdavida.entity.User;
import com.plannerdavida.plannerdavida.repository.ReusableRoutineRepository;
import com.plannerdavida.plannerdavida.repository.RoutineStepCompletionRepository;
import com.plannerdavida.plannerdavida.repository.RoutineStepRepository;
import com.plannerdavida.plannerdavida.service.UserService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.web.server.ResponseStatusException;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

class ReusableRoutineControllerTest {
    private final ReusableRoutineRepository routines = mock(ReusableRoutineRepository.class);
    private final RoutineStepRepository steps = mock(RoutineStepRepository.class);
    private final RoutineStepCompletionRepository completions = mock(RoutineStepCompletionRepository.class);
    private final UserService users = mock(UserService.class);
    private final User currentUser = mock(User.class);
    private final ReusableRoutineController controller = new ReusableRoutineController(
            routines,
            steps,
            completions,
            users,
            Clock.fixed(Instant.parse("2026-12-19T12:30:00Z"), ZoneOffset.UTC)
    );

    @BeforeEach
    void setUp() {
        when(users.defaultUser()).thenReturn(currentUser);
        when(currentUser.getId()).thenReturn(12L);
    }

    @Test
    void createsRoutineAndOrderedStepsForTheAuthenticatedUser() {
        when(routines.countByUserId(12L)).thenReturn(2L);
        when(routines.save(any(ReusableRoutine.class))).thenAnswer(invocation -> {
            ReusableRoutine routine = invocation.getArgument(0);
            routine.setId(8L);
            return routine;
        });
        when(steps.saveAll(any())).thenAnswer(invocation -> {
            List<RoutineStep> savedSteps = invocation.getArgument(0);
            for (int index = 0; index < savedSteps.size(); index++) {
                savedSteps.get(index).setId(100L + index);
            }
            return savedSteps;
        });

        var response = controller.create(new ReusableRoutineController.RoutineRequest(
                "  Antes de sair  ",
                List.of("Conferir a chave", "Pegar os medicamentos")
        ));

        var savedRoutine = org.mockito.ArgumentCaptor.forClass(ReusableRoutine.class);
        verify(routines).save(savedRoutine.capture());
        assertEquals(12L, savedRoutine.getValue().getUserId());
        assertEquals(2, savedRoutine.getValue().getSortOrder());
        assertEquals("Antes de sair", response.title());
        assertEquals(List.of("Conferir a chave", "Pegar os medicamentos"),
                response.steps().stream().map(ReusableRoutineController.RoutineStepResponse::title).toList());
        assertEquals(List.of(0, 1),
                response.steps().stream().map(ReusableRoutineController.RoutineStepResponse::position).toList());
    }

    @Test
    void rejectsBlankOrExcessiveStepListsWithoutCreatingRoutine() {
        assertThrows(ResponseStatusException.class, () -> controller.create(
                new ReusableRoutineController.RoutineRequest("Manhã", List.of("  "))
        ));
        assertThrows(ResponseStatusException.class, () -> controller.create(
                new ReusableRoutineController.RoutineRequest("Manhã", java.util.Collections.nCopies(13, "Etapa"))
        ));

        verify(routines, never()).save(any());
        verify(steps, never()).saveAll(any());
    }

    @Test
    void preventsCompletingStepsFromAnotherRoutine() {
        ReusableRoutine ownedRoutine = new ReusableRoutine();
        ownedRoutine.setId(1L);
        ownedRoutine.setUserId(12L);
        when(routines.findByIdAndUserId(1L, 12L)).thenReturn(java.util.Optional.of(ownedRoutine));
        when(steps.findByIdAndRoutineId(99L, 1L)).thenReturn(java.util.Optional.empty());

        assertThrows(ResponseStatusException.class, () -> controller.completeStep(1L, 99L, null));
        verify(completions, never()).save(any());
    }

    @Test
    void resetsOnlyTheOwnedRoutineCompletionForTheSelectedDay() {
        ReusableRoutine ownedRoutine = new ReusableRoutine();
        ownedRoutine.setId(1L);
        ownedRoutine.setUserId(12L);
        RoutineStep step = new RoutineStep();
        step.setId(31L);
        step.setRoutineId(1L);
        when(routines.findByIdAndUserId(1L, 12L)).thenReturn(java.util.Optional.of(ownedRoutine));
        when(steps.findAllByRoutineIdOrderByStepOrderAsc(1L)).thenReturn(List.of(step));

        controller.reset(1L, java.time.LocalDate.parse("2026-12-19"));

        verify(completions).deleteAllByUserIdAndStepIdInAndCompletionDate(
                12L, List.of(31L), java.time.LocalDate.parse("2026-12-19")
        );
    }
}
