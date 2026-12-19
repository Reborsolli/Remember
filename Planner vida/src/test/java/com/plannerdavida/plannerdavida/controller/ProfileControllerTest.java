package com.plannerdavida.plannerdavida.controller;

import com.plannerdavida.plannerdavida.entity.User;
import com.plannerdavida.plannerdavida.repository.UserRepository;
import com.plannerdavida.plannerdavida.service.UserService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.web.server.ResponseStatusException;

import java.time.LocalDate;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

class ProfileControllerTest {
    private final UserService users = mock(UserService.class);
    private final UserRepository repository = mock(UserRepository.class);
    private final ProfileController controller = new ProfileController(users, repository);
    private final User currentUser = new User("Renata Ferreira", "renata@example.com");

    @BeforeEach
    void setUp() {
        when(users.defaultUser()).thenReturn(currentUser);
        when(repository.save(any(User.class))).thenAnswer(invocation -> invocation.getArgument(0));
    }

    @Test
    void savesFullNameBirthDateAndDiagnosesForTheCurrentUser() {
        var response = controller.saveProfile(new ProfileController.ProfileRequest(
                "  Renata dos Santos Ferreira  ",
                LocalDate.of(1980, 4, 12),
                "  CID-10: G81  "
        ));

        assertEquals("Renata dos Santos Ferreira", response.fullName());
        assertEquals(LocalDate.of(1980, 4, 12), response.dateOfBirth());
        assertEquals("CID-10: G81", response.diagnoses());
        verify(repository).save(currentUser);
    }

    @Test
    void rejectsFutureBirthDateWithoutSaving() {
        var error = assertThrows(
                ResponseStatusException.class,
                () -> controller.saveProfile(new ProfileController.ProfileRequest(
                        "Renata Ferreira",
                        LocalDate.now().plusDays(1),
                        ""
                ))
        );

        assertEquals(400, error.getStatusCode().value());
        verify(repository, never()).save(any(User.class));
    }
}
