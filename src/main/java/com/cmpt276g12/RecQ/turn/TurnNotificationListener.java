package com.cmpt276g12.RecQ.turn;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;

import com.cmpt276g12.RecQ.auth.repository.AppUserRepository;

@Component
public class TurnNotificationListener {

    private static final Logger logger =
            LoggerFactory.getLogger(TurnNotificationListener.class);

    private final AppUserRepository userRepository;
    private final BrevoEmailService emailService;

    public TurnNotificationListener(
            AppUserRepository userRepository,
            BrevoEmailService emailService) {

        this.userRepository = userRepository;
        this.emailService = emailService;
    }

    @TransactionalEventListener(
            phase = TransactionPhase.AFTER_COMMIT)
    public void onTurnCalled(TurnCalledEvent event) {

        try {
            userRepository.findById(event.userId())
                    .ifPresent(user ->
                            emailService.sendTurnNotification(
                                    user.getEmail()));
        } catch (RuntimeException e) {
            logger.warn("Turn notification failed: {}",
                    e.getClass().getSimpleName());
        }
    }
}