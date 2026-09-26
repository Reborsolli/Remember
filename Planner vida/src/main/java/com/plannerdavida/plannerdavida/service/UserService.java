package com.plannerdavida.plannerdavida.service;

import com.plannerdavida.plannerdavida.entity.User;
import com.plannerdavida.plannerdavida.repository.UserRepository;
import org.springframework.stereotype.Service;

@Service
public class UserService {
    private final UserRepository repository;
    public UserService(UserRepository repository){this.repository=repository;}

    public User defaultUser() {
        return repository.findFirstByOrderByIdAsc().orElseGet(() -> repository.save(new User("Ana", "ana@planner.local")));
    }
}
