package com.plannerdavida.plannerdavida.controller;

import com.plannerdavida.plannerdavida.entity.EssentialInfo;
import com.plannerdavida.plannerdavida.entity.User;
import com.plannerdavida.plannerdavida.repository.EssentialInfoRepository;
import com.plannerdavida.plannerdavida.service.UserService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.web.server.ResponseStatusException;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

class EssentialInfoControllerTest {
    private final EssentialInfoRepository repository = mock(EssentialInfoRepository.class);
    private final UserService users = mock(UserService.class);
    private final User currentUser = mock(User.class);
    private final EssentialInfoController controller = new EssentialInfoController(
            repository,
            users,
            Clock.fixed(Instant.parse("2026-12-18T12:00:00Z"), ZoneOffset.UTC)
    );

    @BeforeEach
    void setUp() {
        when(users.defaultUser()).thenReturn(currentUser);
        when(currentUser.getId()).thenReturn(9L);
    }

    @Test
    void returnsEmptyFieldsWhenTheUserHasNoVault() {
        when(repository.findById(9L)).thenReturn(Optional.empty());

        var response = controller.get();

        assertEquals("", response.importantContacts());
        assertEquals("", response.importantLocations());
        verify(repository, never()).save(any());
    }

    @Test
    void savesTrimmedInformationOnlyForTheAuthenticatedUser() {
        when(repository.findById(9L)).thenReturn(Optional.empty());
        when(repository.save(any(EssentialInfo.class))).thenAnswer(invocation -> invocation.getArgument(0));
        var request = new EssentialInfoController.EssentialInfoRequest(
                "  Ana: 11 9999-0000  ",
                "  Amendoim ",
                " O+ ",
                " Vitamina D ",
                " Chave reserva na caixa azul; senha guardada no gerenciador ",
                " Ligar para Ana "
        );

        var response = controller.save(request);

        var saved = org.mockito.ArgumentCaptor.forClass(EssentialInfo.class);
        verify(repository).save(saved.capture());
        assertEquals(9L, saved.getValue().getUserId());
        assertEquals("Ana: 11 9999-0000", response.importantContacts());
        assertEquals("Chave reserva na caixa azul; senha guardada no gerenciador", response.importantLocations());
        assertEquals(Instant.parse("2026-12-18T12:00:00Z"), response.updatedAt());
    }

    @Test
    void rejectsOversizedFieldsWithoutSaving() {
        var request = new EssentialInfoController.EssentialInfoRequest(
                "x".repeat(4001), "", "", "", "", ""
        );

        ResponseStatusException error = assertThrows(
                ResponseStatusException.class,
                () -> controller.save(request)
        );

        assertEquals(400, error.getStatusCode().value());
        verify(repository, never()).save(any());
    }
}
