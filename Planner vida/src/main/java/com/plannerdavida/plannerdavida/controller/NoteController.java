package com.plannerdavida.plannerdavida.controller;

import com.plannerdavida.plannerdavida.entity.Note;
import com.plannerdavida.plannerdavida.repository.NoteRepository;
import com.plannerdavida.plannerdavida.service.UserService;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;
import java.util.*;

@RestController
@RequestMapping("/api/notes")
public class NoteController {
    private final NoteRepository repository;
    private final UserService users;
    public NoteController(NoteRepository repository, UserService users) { this.repository=repository; this.users=users; }


@GetMapping public List<Note> all(){return repository.findByUserIdOrderByUpdatedAtDesc(users.defaultUser().getId());}
@PostMapping public Note create(@RequestBody Note x){x.setUser(users.defaultUser());return repository.save(x);}
@PutMapping("/{id}") public Note update(@PathVariable Long id,@RequestBody Note d){Note x=repository.findByIdAndUserId(id,users.defaultUser().getId()).orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND));x.setTitle(d.getTitle());x.setContent(d.getContent());return repository.save(x);}
@DeleteMapping("/{id}") public void delete(@PathVariable Long id){Note x=repository.findByIdAndUserId(id,users.defaultUser().getId()).orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND));repository.delete(x);}

}
