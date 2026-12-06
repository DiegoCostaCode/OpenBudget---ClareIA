package br.com.diegocosta.openbudget.common.mail;

import br.com.diegocosta.openbudget.common.exception.EmailDeliveryException;
import com.fasterxml.jackson.annotation.JsonInclude;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;

import java.util.List;
import java.util.Map;

@Slf4j
@Service
@ConditionalOnProperty(prefix = "app.mail", name = "provider", havingValue = "brevo")
public class BrevoEmailSender implements EmailSender {

    private final MailProperties mailProperties;
    private final RestClient restClient;

    @Autowired
    public BrevoEmailSender(MailProperties mailProperties) {
        this(mailProperties, RestClient.builder().build());
    }

    BrevoEmailSender(MailProperties mailProperties, RestClient restClient) {
        if (mailProperties.getApiKey() == null || mailProperties.getApiKey().isBlank()) {
            throw new IllegalStateException("MAIL_API_KEY must be configured when MAIL_PROVIDER=brevo");
        }
        this.mailProperties = mailProperties;
        this.restClient = restClient;
    }

    @Override
    public void send(EmailMessage message) {
        Long templateId = resolveTemplateId(message.template());
        BrevoContact sender = resolveSenderOverride();

        BrevoSendRequest payload = new BrevoSendRequest(
                sender,
                List.of(new BrevoContact(message.toEmail(), message.toName())),
                templateId,
                message.params()
        );

        try {
            restClient.post()
                    .uri(mailProperties.getApiUrl())
                    .header("api-key", mailProperties.getApiKey())
                    .contentType(MediaType.APPLICATION_JSON)
                    .accept(MediaType.APPLICATION_JSON)
                    .body(payload)
                    .retrieve()
                    .toBodilessEntity();

            log.info("Email template '{}' sent successfully via Brevo to {}",
                    message.template().getPropertyKey(), message.toEmail());
        } catch (RestClientException ex) {
            log.error("Failed to send email template '{}' via Brevo to {}: {}",
                    message.template().getPropertyKey(), message.toEmail(), ex.getMessage());
            throw new EmailDeliveryException("Unable to send email at this time. Please try again later.", ex);
        }
    }

    private Long resolveTemplateId(EmailTemplate template) {
        String rawTemplateId = mailProperties.getTemplateId(template)
                .orElseThrow(() -> new IllegalStateException(
                        "Brevo template ID is not configured for template '" + template.getPropertyKey()
                                + "'. Set " + template.getEnvVarName() + "."
                ));

        try {
            long parsed = Long.parseLong(rawTemplateId);
            if (parsed <= 0) {
                throw new IllegalStateException(
                        "Invalid Brevo template ID '" + rawTemplateId + "' for template '"
                                + template.getPropertyKey() + "': must be a positive numeric ID."
                );
            }
            return parsed;
        } catch (NumberFormatException ex) {
            throw new IllegalStateException(
                    "Invalid Brevo template ID '" + rawTemplateId + "' for template '"
                            + template.getPropertyKey() + "': must be a positive numeric ID.",
                    ex
            );
        }
    }

    private BrevoContact resolveSenderOverride() {
        String fromEmail = mailProperties.getFromEmail();
        if (fromEmail == null || fromEmail.isBlank()) {
            return null;
        }
        return new BrevoContact(fromEmail.trim(), mailProperties.getFromName());
    }

    @JsonInclude(JsonInclude.Include.NON_NULL)
    record BrevoSendRequest(
            BrevoContact sender,
            List<BrevoContact> to,
            Long templateId,
            Map<String, Object> params
    ) {
    }

    record BrevoContact(String email, String name) {
    }
}
