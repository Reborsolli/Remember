package com.plannerdavida.plannerdavida.controller;

import com.plannerdavida.plannerdavida.entity.Note;
import com.plannerdavida.plannerdavida.entity.NoteAudio;
import com.plannerdavida.plannerdavida.entity.User;
import com.plannerdavida.plannerdavida.repository.NoteAudioRepository;
import com.plannerdavida.plannerdavida.repository.NoteRepository;
import com.plannerdavida.plannerdavida.service.UserService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.server.ResponseStatusException;

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

class NoteControllerTest {
    private final NoteRepository notes = mock(NoteRepository.class);
    private final NoteAudioRepository audios = mock(NoteAudioRepository.class);
    private final UserService users = mock(UserService.class);
    private final User currentUser = mock(User.class);
    private final NoteController controller = new NoteController(notes, audios, users);

    @BeforeEach
    void setUp() {
        when(users.defaultUser()).thenReturn(currentUser);
        when(currentUser.getId()).thenReturn(7L);
    }

    @Test
    void savesAudioForANoteOwnedByCurrentUser() throws Exception {
        when(notes.findByIdAndUserId(12L, 7L)).thenReturn(Optional.of(new Note()));
        when(audios.findById(12L)).thenReturn(Optional.empty());
        MockMultipartFile file = new MockMultipartFile(
                "file",
                "note.webm",
                "audio/webm;codecs=opus",
                new byte[]{1, 2, 3}
        );

        controller.saveAudio(12L, file);

        var saved = org.mockito.ArgumentCaptor.forClass(NoteAudio.class);
        verify(audios).save(saved.capture());
        assertEquals(12L, saved.getValue().getNoteId());
        assertEquals("audio/webm", saved.getValue().getContentType());
        assertEquals(3, saved.getValue().getSizeBytes());
        assertEquals(3, saved.getValue().getAudioData().length);
    }

    @Test
    void rejectsAudioForANoteNotOwnedByCurrentUser() {
        when(notes.findByIdAndUserId(12L, 7L)).thenReturn(Optional.empty());
        MockMultipartFile file = new MockMultipartFile("file", "note.webm", "audio/webm", new byte[]{1});

        ResponseStatusException exception = assertThrows(
                ResponseStatusException.class,
                () -> controller.saveAudio(12L, file)
        );

        assertEquals(404, exception.getStatusCode().value());
        verify(audios, never()).save(any());
    }

    @Test
    void rejectsUnsupportedAudioTypes() {
        when(notes.findByIdAndUserId(12L, 7L)).thenReturn(Optional.of(new Note()));
        MockMultipartFile file = new MockMultipartFile("file", "note.txt", "text/plain", new byte[]{1});

        ResponseStatusException exception = assertThrows(
                ResponseStatusException.class,
                () -> controller.saveAudio(12L, file)
        );

        assertEquals(415, exception.getStatusCode().value());
        verify(audios, never()).save(any());
    }

    @Test
    void rejectsAudioLargerThanEightMegabytes() {
        when(notes.findByIdAndUserId(12L, 7L)).thenReturn(Optional.of(new Note()));
        MultipartFile file = mock(MultipartFile.class);
        when(file.isEmpty()).thenReturn(false);
        when(file.getSize()).thenReturn(8L * 1024 * 1024 + 1);

        ResponseStatusException exception = assertThrows(
                ResponseStatusException.class,
                () -> controller.saveAudio(12L, file)
        );

        assertEquals(413, exception.getStatusCode().value());
        verify(audios, never()).save(any());
    }
}
