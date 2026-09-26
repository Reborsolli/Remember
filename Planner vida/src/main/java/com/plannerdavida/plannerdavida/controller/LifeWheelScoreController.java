package com.plannerdavida.plannerdavida.controller;

import com.plannerdavida.plannerdavida.entity.LifeWheelScore;
import com.plannerdavida.plannerdavida.repository.LifeWheelScoreRepository;
import com.plannerdavida.plannerdavida.service.UserService;
import org.springframework.web.bind.annotation.*;
import java.util.*;

@RestController
@RequestMapping("/api/life-wheel")
public class LifeWheelScoreController {
    private final LifeWheelScoreRepository repository;
    private final UserService users;
    public LifeWheelScoreController(LifeWheelScoreRepository repository, UserService users) { this.repository=repository; this.users=users; }


@GetMapping public List<LifeWheelScore> all(){return repository.findByUserIdOrderByAreaAsc(users.defaultUser().getId());}
@PutMapping("/{area}") public LifeWheelScore upsert(@PathVariable String area,@RequestBody LifeWheelScore d){var all=repository.findByUserIdOrderByAreaAsc(users.defaultUser().getId());var x=all.stream().filter(s->s.getArea().equalsIgnoreCase(area)).findFirst().orElseGet(()->{var n=new LifeWheelScore();n.setArea(area);n.setUser(users.defaultUser());return n;});x.setScore(Math.max(0,Math.min(10,d.getScore())));return repository.save(x);}

}
