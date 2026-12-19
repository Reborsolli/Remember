package com.plannerdavida.plannerdavida.controller;

import com.plannerdavida.plannerdavida.entity.ReusableRoutine;
import com.plannerdavida.plannerdavida.entity.RoutineStep;
import com.plannerdavida.plannerdavida.entity.RoutineStepCompletion;
import com.plannerdavida.plannerdavida.repository.ReusableRoutineRepository;
import com.plannerdavida.plannerdavida.repository.RoutineStepCompletionRepository;
import com.plannerdavida.plannerdavida.repository.RoutineStepRepository;
import com.plannerdavida.plannerdavida.service.UserService;
import jakarta.transaction.Transactional;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.util.Collection;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

@RestController
@RequestMapping("/api/routines")
public class ReusableRoutineController {
    private static final int MAX_STEPS = 12;

    private final ReusableRoutineRepository routines;
    private final RoutineStepRepository steps;
    private final RoutineStepCompletionRepository completions;
    private final UserService users;
    private final Clock clock;

    public ReusableRoutineController(
            ReusableRoutineRepository routines,
            RoutineStepRepository steps,
            RoutineStepCompletionRepository completions,
            UserService users,
            Clock clock
    ) {
        this.routines = routines;
        this.steps = steps;
        this.completions = completions;
        this.users = users;
        this.clock = clock;
    }

    @GetMapping
    public List<RoutineResponse> list(@RequestParam(required = false) LocalDate date) {
        Long userId = users.defaultUser().getId();
        LocalDate selectedDate = date == null ? LocalDate.now(clock) : date;
        List<ReusableRoutine> routineList = routines.findAllByUserIdOrderBySortOrderAscIdAsc(userId);
        if (routineList.isEmpty()) return List.of();

        List<Long> routineIds = routineList.stream().map(ReusableRoutine::getId).toList();
        List<RoutineStep> stepList = steps.findAllByRoutineIdInOrderByRoutineIdAscStepOrderAsc(routineIds);
        Set<Long> completedStepIds = completions.findAllByUserIdAndCompletionDate(userId, selectedDate).stream()
                .map(RoutineStepCompletion::getStepId)
                .collect(Collectors.toSet());
        return routineList.stream()
                .map(routine -> toResponse(
                        routine,
                        stepList.stream().filter(step -> step.getRoutineId().equals(routine.getId())).toList(),
                        completedStepIds
                ))
                .toList();
    }

    @PostMapping
    @Transactional
    public RoutineResponse create(@RequestBody RoutineRequest request) {
        List<String> titles = validatedStepTitles(request);
        Long userId = users.defaultUser().getId();

        ReusableRoutine routine = new ReusableRoutine();
        routine.setUserId(userId);
        routine.setTitle(validatedRoutineTitle(request.title()));
        routine.setSortOrder((int) routines.countByUserId(userId));
        routine.setCreatedAt(Instant.now(clock));
        routine = routines.save(routine);

        List<RoutineStep> savedSteps = saveSteps(routine.getId(), titles);
        return toResponse(routine, savedSteps, Set.of());
    }

    @PutMapping("/{routineId}")
    @Transactional
    public RoutineResponse update(@PathVariable Long routineId, @RequestBody RoutineRequest request) {
        List<String> titles = validatedStepTitles(request);
        Long userId = users.defaultUser().getId();
        ReusableRoutine routine = requireRoutine(routineId, userId);
        routine.setTitle(validatedRoutineTitle(request.title()));
        routine = routines.save(routine);

        steps.deleteAllByRoutineId(routineId);
        steps.flush();
        List<RoutineStep> savedSteps = saveSteps(routineId, titles);
        return toResponse(routine, savedSteps, Set.of());
    }

    @DeleteMapping("/{routineId}")
    @Transactional
    public void delete(@PathVariable Long routineId) {
        ReusableRoutine routine = requireRoutine(routineId, users.defaultUser().getId());
        routines.delete(routine);
    }

    @PostMapping("/{routineId}/steps/{stepId}/completion")
    @Transactional
    public void completeStep(
            @PathVariable Long routineId,
            @PathVariable Long stepId,
            @RequestParam(required = false) LocalDate date
    ) {
        Long userId = users.defaultUser().getId();
        requireOwnedStep(routineId, stepId, userId);
        LocalDate completionDate = date == null ? LocalDate.now(clock) : date;
        if (completions.findByUserIdAndStepIdAndCompletionDate(userId, stepId, completionDate).isPresent()) return;

        RoutineStepCompletion completion = new RoutineStepCompletion();
        completion.setUserId(userId);
        completion.setStepId(stepId);
        completion.setCompletionDate(completionDate);
        completion.setCompletedAt(Instant.now(clock));
        completions.save(completion);
    }

    @DeleteMapping("/{routineId}/steps/{stepId}/completion")
    @Transactional
    public void uncompleteStep(
            @PathVariable Long routineId,
            @PathVariable Long stepId,
            @RequestParam(required = false) LocalDate date
    ) {
        Long userId = users.defaultUser().getId();
        requireOwnedStep(routineId, stepId, userId);
        LocalDate completionDate = date == null ? LocalDate.now(clock) : date;
        completions.deleteByUserIdAndStepIdAndCompletionDate(userId, stepId, completionDate);
    }

    @DeleteMapping("/{routineId}/completions")
    @Transactional
    public void reset(
            @PathVariable Long routineId,
            @RequestParam(required = false) LocalDate date
    ) {
        Long userId = users.defaultUser().getId();
        requireRoutine(routineId, userId);
        LocalDate completionDate = date == null ? LocalDate.now(clock) : date;
        List<Long> stepIds = steps.findAllByRoutineIdOrderByStepOrderAsc(routineId).stream()
                .map(RoutineStep::getId)
                .toList();
        if (!stepIds.isEmpty()) completions.deleteAllByUserIdAndStepIdInAndCompletionDate(userId, stepIds, completionDate);
    }

    private ReusableRoutine requireRoutine(Long routineId, Long userId) {
        return routines.findByIdAndUserId(routineId, userId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Routine not found"));
    }

    private void requireOwnedStep(Long routineId, Long stepId, Long userId) {
        requireRoutine(routineId, userId);
        if (steps.findByIdAndRoutineId(stepId, routineId).isEmpty()) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Routine step not found");
        }
    }

    private List<RoutineStep> saveSteps(Long routineId, List<String> titles) {
        List<RoutineStep> newSteps = java.util.stream.IntStream.range(0, titles.size())
                .mapToObj(index -> {
                    RoutineStep step = new RoutineStep();
                    step.setRoutineId(routineId);
                    step.setTitle(titles.get(index));
                    step.setStepOrder(index);
                    return step;
                })
                .toList();
        return steps.saveAll(newSteps);
    }

    private static String validatedRoutineTitle(String title) {
        String normalized = title == null ? "" : title.trim();
        if (normalized.isBlank() || normalized.length() > 80) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Routine name must contain 1 to 80 characters");
        }
        return normalized;
    }

    private static List<String> validatedStepTitles(RoutineRequest request) {
        if (request == null || request.steps() == null || request.steps().isEmpty() || request.steps().size() > MAX_STEPS) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "A routine must have 1 to 12 steps");
        }
        List<String> titles = request.steps().stream()
                .map(title -> title == null ? "" : title.trim())
                .toList();
        if (titles.stream().anyMatch(title -> title.isBlank() || title.length() > 120)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Each routine step must contain 1 to 120 characters");
        }
        return titles;
    }

    private static RoutineResponse toResponse(ReusableRoutine routine, Collection<RoutineStep> steps, Set<Long> completedStepIds) {
        List<RoutineStepResponse> stepResponses = steps.stream()
                .map(step -> new RoutineStepResponse(
                        step.getId(),
                        step.getTitle(),
                        step.getStepOrder(),
                        completedStepIds.contains(step.getId())
                ))
                .toList();
        return new RoutineResponse(routine.getId(), routine.getTitle(), stepResponses);
    }

    public record RoutineRequest(String title, List<String> steps) {}
    public record RoutineResponse(Long id, String title, List<RoutineStepResponse> steps) {}
    public record RoutineStepResponse(Long id, String title, int position, boolean completed) {}
}
