package com.plannerdavida.plannerdavida.controller;

import com.plannerdavida.plannerdavida.entity.Priority;
import com.plannerdavida.plannerdavida.repository.PriorityRepository;
import com.plannerdavida.plannerdavida.service.UserService;
import org.springframework.web.bind.annotation.*;
import java.time.LocalDate;
import java.util.*;

@RestController
@RequestMapping("/api/priorities")
public class PriorityController {
    private final PriorityRepository repository;
    private final UserService users;
    public PriorityController(PriorityRepository repository, UserService users) { this.repository=repository; this.users=users; }


@GetMapping public List<Priority> day(@RequestParam(required=false) LocalDate date){return repository.findByUserIdAndPriorityDateOrderByIdAsc(users.defaultUser().getId(),date==null?LocalDate.now():date);}
@PostMapping public Priority create(@RequestBody Priority x){x.setUser(users.defaultUser());if(x.getPriorityDate()==null)x.setPriorityDate(LocalDate.now());return repository.save(x);}
@PutMapping("/{id}") public Priority update(@PathVariable Long id,@RequestBody Priority d){var x=repository.findById(id).orElseThrow();x.setTitle(d.getTitle());x.setPriorityDate(d.getPriorityDate());x.setCompleted(d.isCompleted());return repository.save(x);}
@DeleteMapping("/{id}") public void delete(@PathVariable Long id){repository.deleteById(id);}

}
