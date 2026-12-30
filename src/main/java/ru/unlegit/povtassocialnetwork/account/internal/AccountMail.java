package ru.unlegit.povtassocialnetwork.account.internal;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.mail.*;
import org.springframework.scheduling.annotation.*;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionalEventListener;
import ru.unlegit.povtassocialnetwork.account.internal.service.AccountService;

@Component
@EnableAsync
@RequiredArgsConstructor
@Slf4j
public class AccountMail {
    private final CredentialsService credentials;
    private final MailSender mail;
    @Value("${app.mail.enabled}") private boolean enabled;
    @Value("${app.mail.from}") private String from;

    @Async
    @TransactionalEventListener
    public void registered(AccountService.Registered account) {
        if (enabled) credentials.requestVerification(account.userId());
    }

    @Async
    @TransactionalEventListener
    public void send(CredentialsService.MailCode code) {
        if (!enabled) return;
        var message = new SimpleMailMessage();
        message.setFrom(from);
        message.setTo(code.email());
        message.setSubject(code.purpose().equals("VERIFY") ? "Подтверждение почты POVTAS" : "Сброс пароля POVTAS");
        message.setText("Одноразовый код действует 30 минут. Никому его не сообщайте.\n" + code.token());
        try {
            mail.send(message);
        } catch (MailException failure) {
            log.warn("Account mail delivery failed");
        }
    }
}
