package com.cmpt276g12.RecQ.turn;

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import org.junit.jupiter.api.Test;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import com.cmpt276g12.RecQ.auth.model.AppUser;
import com.cmpt276g12.RecQ.auth.repository.AppUserRepository;

class TurnNotificationListenerTest {

    private final AppUserRepository userRepository =
            mock(AppUserRepository.class);

    private final BrevoEmailService emailService =
            mock(BrevoEmailService.class);

    private final TurnNotificationListener listener =
            new TurnNotificationListener(
                    userRepository, emailService);

    @Test
    void shouldSendEmailToCalledUser() {

        AppUser user = mock(AppUser.class);

        when(user.getEmail())
                .thenReturn("student@example.com");

        when(userRepository.findById(10L))
                .thenReturn(Optional.of(user));

        listener.onTurnCalled(new TurnCalledEvent(10L));

        verify(emailService)
                .sendTurnNotification("student@example.com");
    }

    @Test
    void shouldNotSendEmailWhenUserDoesNotExist() {

        when(userRepository.findById(99L))
                .thenReturn(Optional.empty());

        listener.onTurnCalled(new TurnCalledEvent(99L));

        verifyNoInteractions(emailService);
    }

    @Test
    void shouldHandleEmailServiceFailure() {

        AppUser user = mock(AppUser.class);

        when(user.getEmail())
                .thenReturn("student@example.com");

        when(userRepository.findById(10L))
                .thenReturn(Optional.of(user));

        when(emailService.sendTurnNotification(
                "student@example.com"))
                .thenThrow(new RuntimeException("API failure"));

        assertDoesNotThrow(() ->
                listener.onTurnCalled(
                        new TurnCalledEvent(10L)));
    }
}
