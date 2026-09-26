package com.plannerdavida.plannerdavida.controller;

import com.plannerdavida.plannerdavida.entity.DailyGoal;
import com.plannerdavida.plannerdavida.repository.DailyGoalRepository;
import com.plannerdavida.plannerdavida.service.UserService;
import org.springframework.web.bind.annotation.*;
import java.time.LocalDate;
import java.util.*;

@RestController
@RequestMapping("/api/daily-goals")
public class DailyGoalController {
    private final DailyGoalRepository repository;
    private final UserService users;
    public DailyGoalController(DailyGoalRepository repository, UserService users) { this.repository=repository; this.users=users; }


@GetMapping public List<DailyGoal> day(@RequestParam(required=false) LocalDate date){return repository.findByUserIdAndGoalDateOrderByIdAsc(users.defaultUser().getId(),date==null?LocalDate.now():date);}
@PostMapping public DailyGoal create(@RequestBody DailyGoal x){x.setUser(users.defaultUser());if(x.getGoalDate()==null)x.setGoalDate(LocalDate.now());return repository.save(x);}
@PutMapping("/{id}") public DailyGoal update(@PathVariable Long id,@RequestBody DailyGoal d){var x=repository.findById(id).orElseThrow();x.setTitle(d.getTitle());x.setGoalDate(d.getGoalDate());x.setCompleted(d.isCompleted());return repository.save(x);}
@DeleteMapping("/{id}") public void delete(@PathVariable Long id){repository.deleteById(id);}

}
