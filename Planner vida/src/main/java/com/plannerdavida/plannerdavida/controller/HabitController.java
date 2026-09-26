package com.plannerdavida.plannerdavida.controller;

import com.plannerdavida.plannerdavida.entity.Habit;
import com.plannerdavida.plannerdavida.repository.HabitRepository;
import com.plannerdavida.plannerdavida.service.UserService;
import org.springframework.web.bind.annotation.*;
import java.util.*;

@RestController
@RequestMapping("/api/habits")
public class HabitController {
    private final HabitRepository repository;
    private final UserService users;
    public HabitController(HabitRepository repository, UserService users) { this.repository=repository; this.users=users; }


@GetMapping public List<Habit> all(){ return repository.findByUserIdAndActiveTrueOrderByIdAsc(users.defaultUser().getId()); }
@PostMapping public Habit create(@RequestBody Habit item){item.setUser(users.defaultUser());item.setActive(true);return repository.save(item);}
@PutMapping("/{id}") public Habit update(@PathVariable Long id,@RequestBody Habit data){Habit x=repository.findById(id).orElseThrow();x.setName(data.getName());x.setDescription(data.getDescription());x.setActive(data.isActive());return repository.save(x);}
@DeleteMapping("/{id}") public void delete(@PathVariable Long id){repository.deleteById(id);}

}
