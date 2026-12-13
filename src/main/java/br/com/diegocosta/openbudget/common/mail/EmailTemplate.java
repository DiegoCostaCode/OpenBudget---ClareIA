package br.com.diegocosta.openbudget.common.mail;

import java.util.Locale;

public enum EmailTemplate {

    PASSWORD_RESET("password-reset"),
    EMAIL_VERIFICATION("email-verification");

    private final String propertyKey;

    EmailTemplate(String propertyKey) {
        this.propertyKey = propertyKey;
    }

    public String getPropertyKey() {
        return propertyKey;
    }

    public String getEnvVarName() {
        return "MAIL_TEMPLATE_" + propertyKey.toUpperCase(Locale.ROOT).replace('-', '_');
    }
}
