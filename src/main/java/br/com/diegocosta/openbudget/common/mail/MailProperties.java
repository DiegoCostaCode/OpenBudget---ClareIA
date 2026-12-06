package br.com.diegocosta.openbudget.common.mail;

import lombok.Getter;
import lombok.Setter;
import org.springframework.boot.context.properties.ConfigurationProperties;

import java.util.HashMap;
import java.util.Map;
import java.util.Optional;

@Getter
@Setter
@ConfigurationProperties(prefix = "app.mail")
public class MailProperties {

    private String provider = "log";
    private String apiKey = "";
    private String apiUrl = "https://api.brevo.com/v3/smtp/email";
    private String fromEmail = "";
    private String fromName = "OpenBudget";
    private Map<String, String> templates = new HashMap<>();

    public Optional<String> getTemplateId(EmailTemplate template) {
        if (template == null || templates == null) {
            return Optional.empty();
        }
        String value = templates.get(template.getPropertyKey());
        if (value == null || value.isBlank()) {
            return Optional.empty();
        }
        return Optional.of(value.trim());
    }
}
