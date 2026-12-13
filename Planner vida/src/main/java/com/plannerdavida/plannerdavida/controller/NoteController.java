package com.plannerdavida.plannerdavida.controller;

import com.plannerdavida.plannerdavida.entity.Note;
import com.plannerdavida.plannerdavida.entity.NoteAudio;
import com.plannerdavida.plannerdavida.repository.NoteAudioRepository;
import com.plannerdavida.plannerdavida.repository.NoteRepository;
import com.plannerdavida.plannerdavida.service.UserService;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.http.HttpStatus;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;
import java.io.IOException;
import java.util.*;

@RestController
@RequestMapping("/api/notes")
public class NoteController {
    private static final int MAX_AUDIO_BYTES = 8 * 1024 * 1024;
    private static final Set<String> ALLOWED_AUDIO_TYPES = Set.of(
            "audio/mp4",
            "audio/mpeg",
            "audio/ogg",
            "audio/wav",
            "audio/webm",
            "audio/x-wav"
    );

    private final NoteRepository repository;
    private final NoteAudioRepository audioRepository;
    private final UserService users;
    public NoteController(NoteRepository repository, NoteAudioRepository audioRepository, UserService users) {
        this.repository = repository;
        this.audioRepository = audioRepository;
        this.users = users;
    }


@GetMapping public List<Note> all(){return repository.findByUserIdOrderByUpdatedAtDesc(users.defaultUser().getId());}
@PostMapping public Note create(@RequestBody Note x){x.setUser(users.defaultUser());return repository.save(x);}
@PutMapping("/{id}") public Note update(@PathVariable Long id,@RequestBody Note d){Note x=repository.findByIdAndUserId(id,users.defaultUser().getId()).orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND));x.setTitle(d.getTitle());x.setContent(d.getContent());return repository.save(x);}
@DeleteMapping("/{id}") public void delete(@PathVariable Long id){Note x=repository.findByIdAndUserId(id,users.defaultUser().getId()).orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND));repository.delete(x);}

    @PostMapping(value = "/{id}/audio", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ResponseEntity<Void> saveAudio(@PathVariable Long id, @RequestParam("file") MultipartFile file)
            throws IOException {
        Note note = findOwnedNote(id);
        if (file.isEmpty()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Audio file is empty");
        }
        if (file.getSize() > MAX_AUDIO_BYTES) {
            throw new ResponseStatusException(HttpStatus.PAYLOAD_TOO_LARGE, "Audio exceeds the 8 MB limit");
        }

        String contentType = Optional.ofNullable(file.getContentType())
                .orElse("")
                .split(";", 2)[0]
                .trim()
                .toLowerCase(Locale.ROOT);
        if (!ALLOWED_AUDIO_TYPES.contains(contentType)) {
            throw new ResponseStatusException(HttpStatus.UNSUPPORTED_MEDIA_TYPE, "Unsupported audio format");
        }

        NoteAudio audio = audioRepository.findById(id).orElseGet(NoteAudio::new);
        audio.setNote(note);
        audio.setAudioData(file.getBytes());
        audio.setContentType(contentType);
        audio.setSizeBytes((int) file.getSize());
        audioRepository.save(audio);
        return ResponseEntity.noContent().build();
    }

    @GetMapping("/{id}/audio")
    public ResponseEntity<byte[]> getAudio(@PathVariable Long id) {
        findOwnedNote(id);
        return audioRepository.findById(id)
                .map(audio -> ResponseEntity.ok()
                        .contentType(MediaType.parseMediaType(audio.getContentType()))
                        .header("X-Content-Type-Options", "nosniff")
                        .header("Cache-Control", "no-store")
                        .body(audio.getAudioData()))
                .orElseGet(() -> ResponseEntity.noContent().build());
    }

    @DeleteMapping("/{id}/audio")
    public ResponseEntity<Void> deleteAudio(@PathVariable Long id) {
        findOwnedNote(id);
        audioRepository.findById(id).ifPresent(audioRepository::delete);
        return ResponseEntity.noContent().build();
    }

    private Note findOwnedNote(Long id) {
        return repository.findByIdAndUserId(id, users.defaultUser().getId())
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND));
    }

}
