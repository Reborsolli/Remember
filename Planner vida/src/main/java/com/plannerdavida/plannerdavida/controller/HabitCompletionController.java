package com.plannerdavida.plannerdavida.controller;

import com.plannerdavida.plannerdavida.entity.*;
import com.plannerdavida.plannerdavida.repository.*;
import com.plannerdavida.plannerdavida.service.UserService;
import org.springframework.web.bind.annotation.*;
import java.time.LocalDate;
import java.util.*;

@RestController
@RequestMapping("/api/habits")
public class HabitCompletionController {
 private final HabitRepository habits; private final HabitCompletionRepository completions; private final UserService users;
 public HabitCompletionController(HabitRepository habits,HabitCompletionRepository completions,UserService users){this.habits=habits;this.completions=completions;this.users=users;}
 @GetMapping("/completions") public List<HabitCompletion> day(@RequestParam LocalDate date){return completions.findByHabitUserIdAndCompletionDate(users.defaultUser().getId(),date);}
 @GetMapping("/completions/month") public List<HabitCompletion> month(@RequestParam LocalDate start,@RequestParam LocalDate end){return completions.findByHabitUserIdAndCompletionDateBetween(users.defaultUser().getId(),start,end);}
 @PostMapping("/{id}/completion") public HabitCompletion toggle(@PathVariable Long id,@RequestParam LocalDate date){
   var existing=completions.findByHabitIdAndCompletionDate(id,date);
   if(existing.isPresent()){completions.delete(existing.get());return null;}
   Habit h=habits.findById(id).orElseThrow(); HabitCompletion c=new HabitCompletion();c.setHabit(h);c.setCompletionDate(date);return completions.save(c);
 }
}
