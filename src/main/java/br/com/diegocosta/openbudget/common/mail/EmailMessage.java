package br.com.diegocosta.openbudget.common.mail;

import java.util.Map;
import java.util.Objects;

public record EmailMessage(
        String toEmail,
        String toName,
        EmailTemplate template,
        Map<String, Object> params
) {
    public EmailMessage {
        Objects.requireNonNull(template, "Email template must not be null");
        params = params == null ? Map.of() : Map.copyOf(params);
    }
}
