package br.com.diegocosta.openbudget.common.mail;

import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Service;

@Slf4j
@Service
@ConditionalOnProperty(prefix = "app.mail", name = "provider", havingValue = "log", matchIfMissing = true)
public class LogEmailSender implements EmailSender {

    @Override
    public void send(EmailMessage message) {
        log.info(
                "[LOG EMAIL SENDER] To: {} <{}> | Template: {} | Params: {}",
                message.toName(),
                message.toEmail(),
                message.template(),
                message.params()
        );
    }
}
