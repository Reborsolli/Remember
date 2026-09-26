package com.plannerdavida.plannerdavida.controller;

import com.plannerdavida.plannerdavida.entity.Goal;
import com.plannerdavida.plannerdavida.repository.GoalRepository;
import com.plannerdavida.plannerdavida.service.UserService;
import org.springframework.web.bind.annotation.*;
import java.util.*;

@RestController
@RequestMapping("/api/goals")
public class GoalController {
    private final GoalRepository repository;
    private final UserService users;
    public GoalController(GoalRepository repository, UserService users) { this.repository=repository; this.users=users; }


@GetMapping public List<Goal> all(){ return repository.findByUserIdOrderByDueDateAsc(users.defaultUser().getId()); }
@PostMapping public Goal create(@RequestBody Goal item){  item.setUser(users.defaultUser()); if(item.getProgress()==null)item.setProgress(0); return repository.save(item); }
@PutMapping("/{id}") public Goal update(@PathVariable Long id,@RequestBody Goal data){ Goal x=repository.findById(id).orElseThrow(); x.setTitle(data.getTitle());x.setDescription(data.getDescription());x.setDueDate(data.getDueDate());x.setProgress(data.getProgress());x.setCompleted(data.isCompleted());return repository.save(x);}
@DeleteMapping("/{id}") public void delete(@PathVariable Long id){repository.deleteById(id);}

}
