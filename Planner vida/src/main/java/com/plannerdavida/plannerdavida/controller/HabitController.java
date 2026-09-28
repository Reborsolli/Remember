package com.plannerdavida.plannerdavida.controller;

import com.plannerdavida.plannerdavida.entity.Habit;
import com.plannerdavida.plannerdavida.repository.HabitRepository;
import com.plannerdavida.plannerdavida.service.UserService;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/habits")
public class HabitController {

    private final HabitRepository repository;
    private final UserService users;

    public HabitController(HabitRepository repository, UserService users) {
        this.repository = repository;
        this.users = users;
    }

    @GetMapping
    public List<HabitResponse> all() {
        return repository
                .findByUserIdAndActiveTrueOrderByIdAsc(users.defaultUser().getId())
                .stream()
                .map(this::toResponse)
                .toList();
    }

    @PostMapping
    public HabitResponse create(@RequestBody Habit item) {
        item.setUser(users.defaultUser());
        item.setActive(true);
        return toResponse(repository.save(item));
    }

    @PutMapping("/{id}")
    public HabitResponse update(@PathVariable Long id, @RequestBody Habit data) {
        Habit habit = repository.findById(id).orElseThrow();
        habit.setName(data.getName());
        habit.setDescription(data.getDescription());
        habit.setActive(data.isActive());
        return toResponse(repository.save(habit));
    }

    @DeleteMapping("/{id}")
    public void delete(@PathVariable Long id) {
        repository.deleteById(id);
    }

    private HabitResponse toResponse(Habit habit) {
        return new HabitResponse(
                habit.getId(),
                habit.getName(),
                habit.getDescription(),
                habit.isActive()
        );
    }

    public record HabitResponse(
            Long id,
            String name,
            String description,
            boolean active
    ) {}
}
