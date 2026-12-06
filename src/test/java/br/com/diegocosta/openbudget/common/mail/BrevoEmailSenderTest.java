package br.com.diegocosta.openbudget.common.mail;

import br.com.diegocosta.openbudget.common.exception.EmailDeliveryException;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.RestClient;

import java.util.HashMap;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.*;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withServerError;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;

class BrevoEmailSenderTest {

    @Test
    @DisplayName("Should fail fast when MAIL_API_KEY is missing for Brevo provider")
    void shouldFailFastWithoutApiKey() {
        MailProperties props = new MailProperties();
        props.setProvider("brevo");
        props.setApiKey("");

        assertThrows(IllegalStateException.class, () -> new BrevoEmailSender(props));
    }

    @Test
    @DisplayName("Should send HTTP POST request to Brevo with templateId, params, and sender when fromEmail is set")
    void shouldSendEmailWithSenderOverrideWhenFromEmailConfigured() {
        MailProperties props = new MailProperties();
        props.setProvider("brevo");
        props.setApiKey("test-brevo-key");
        props.setApiUrl("https://api.brevo.com/v3/smtp/email");
        props.setFromEmail("noreply@openbudget.com.br");
        props.setFromName("OpenBudget");
        props.setTemplates(new HashMap<>(Map.of("password-reset", "42")));

        RestClient.Builder builder = RestClient.builder();
        MockRestServiceServer server = MockRestServiceServer.bindTo(builder).build();
        BrevoEmailSender sender = new BrevoEmailSender(props, builder.build());

        server.expect(requestTo("https://api.brevo.com/v3/smtp/email"))
                .andExpect(method(HttpMethod.POST))
                .andExpect(header("api-key", "test-brevo-key"))
                .andExpect(content().contentType(MediaType.APPLICATION_JSON))
                .andExpect(jsonPath("$.sender.email").value("noreply@openbudget.com.br"))
                .andExpect(jsonPath("$.sender.name").value("OpenBudget"))
                .andExpect(jsonPath("$.to[0].email").value("user@example.com"))
                .andExpect(jsonPath("$.to[0].name").value("Diego"))
                .andExpect(jsonPath("$.templateId").value(42))
                .andExpect(jsonPath("$.params.name").value("Diego"))
                .andExpect(jsonPath("$.params.code").value("123456"))
                .andExpect(jsonPath("$.params.ttlMinutes").value(15))
                .andRespond(withSuccess("{\"messageId\":\"<123>\"}", MediaType.APPLICATION_JSON));

        sender.send(new EmailMessage(
                "user@example.com",
                "Diego",
                EmailTemplate.PASSWORD_RESET,
                Map.of("name", "Diego", "code", "123456", "ttlMinutes", 15L)
        ));

        server.verify();
    }

    @Test
    @DisplayName("Should omit sender from JSON payload when fromEmail is blank")
    void shouldOmitSenderWhenFromEmailIsBlank() {
        MailProperties props = new MailProperties();
        props.setProvider("brevo");
        props.setApiKey("test-brevo-key");
        props.setApiUrl("https://api.brevo.com/v3/smtp/email");
        props.setFromEmail("   ");
        props.setTemplates(new HashMap<>(Map.of("password-reset", "7")));

        RestClient.Builder builder = RestClient.builder();
        MockRestServiceServer server = MockRestServiceServer.bindTo(builder).build();
        BrevoEmailSender sender = new BrevoEmailSender(props, builder.build());

        server.expect(requestTo("https://api.brevo.com/v3/smtp/email"))
                .andExpect(method(HttpMethod.POST))
                .andExpect(header("api-key", "test-brevo-key"))
                .andExpect(jsonPath("$.sender").doesNotExist())
                .andExpect(jsonPath("$.to[0].email").value("user@example.com"))
                .andExpect(jsonPath("$.templateId").value(7))
                .andExpect(jsonPath("$.params.code").value("654321"))
                .andRespond(withSuccess("{\"messageId\":\"<456>\"}", MediaType.APPLICATION_JSON));

        sender.send(new EmailMessage(
                "user@example.com",
                "Diego",
                EmailTemplate.PASSWORD_RESET,
                Map.of("code", "654321")
        ));

        server.verify();
    }

    @Test
    @DisplayName("Should throw IllegalStateException when template ID is missing or blank")
    void shouldThrowWhenTemplateIdIsMissing() {
        MailProperties props = new MailProperties();
        props.setProvider("brevo");
        props.setApiKey("test-brevo-key");

        BrevoEmailSender sender = new BrevoEmailSender(props, RestClient.builder().build());

        IllegalStateException ex = assertThrows(
                IllegalStateException.class,
                () -> sender.send(new EmailMessage(
                        "user@example.com",
                        "Diego",
                        EmailTemplate.PASSWORD_RESET,
                        Map.of("code", "123456")
                ))
        );

        assertTrue(ex.getMessage().contains("password-reset"));
        assertTrue(ex.getMessage().contains("MAIL_TEMPLATE_PASSWORD_RESET"));
    }

    @Test
    @DisplayName("Should throw IllegalStateException when template ID is non-numeric or non-positive")
    void shouldThrowWhenTemplateIdIsNotPositiveLong() {
        MailProperties nonNumericProps = new MailProperties();
        nonNumericProps.setProvider("brevo");
        nonNumericProps.setApiKey("test-brevo-key");
        nonNumericProps.setTemplates(new HashMap<>(Map.of("password-reset", "not-a-number")));

        BrevoEmailSender nonNumericSender = new BrevoEmailSender(nonNumericProps, RestClient.builder().build());

        IllegalStateException nonNumericEx = assertThrows(
                IllegalStateException.class,
                () -> nonNumericSender.send(new EmailMessage(
                        "user@example.com",
                        "Diego",
                        EmailTemplate.PASSWORD_RESET,
                        Map.of("code", "123456")
                ))
        );
        assertTrue(nonNumericEx.getMessage().contains("password-reset"));

        MailProperties zeroProps = new MailProperties();
        zeroProps.setProvider("brevo");
        zeroProps.setApiKey("test-brevo-key");
        zeroProps.setTemplates(new HashMap<>(Map.of("password-reset", "0")));

        BrevoEmailSender zeroSender = new BrevoEmailSender(zeroProps, RestClient.builder().build());

        assertThrows(
                IllegalStateException.class,
                () -> zeroSender.send(new EmailMessage(
                        "user@example.com",
                        "Diego",
                        EmailTemplate.PASSWORD_RESET,
                        Map.of("code", "123456")
                ))
        );
    }

    @Test
    @DisplayName("Should wrap Brevo HTTP failures in EmailDeliveryException")
    void shouldThrowEmailDeliveryExceptionOnProviderFailure() {
        MailProperties props = new MailProperties();
        props.setProvider("brevo");
        props.setApiKey("test-brevo-key");
        props.setApiUrl("https://api.brevo.com/v3/smtp/email");
        props.setFromEmail("noreply@openbudget.com.br");
        props.setTemplates(new HashMap<>(Map.of("password-reset", "12")));

        RestClient.Builder builder = RestClient.builder();
        MockRestServiceServer server = MockRestServiceServer.bindTo(builder).build();
        BrevoEmailSender sender = new BrevoEmailSender(props, builder.build());

        server.expect(requestTo("https://api.brevo.com/v3/smtp/email"))
                .andRespond(withServerError());

        assertThrows(
                EmailDeliveryException.class,
                () -> sender.send(new EmailMessage(
                        "user@example.com",
                        "Diego",
                        EmailTemplate.PASSWORD_RESET,
                        Map.of("code", "123456")
                ))
        );
    }

    @Test
    @DisplayName("EmailMessage should validate non-null template and normalize params to an unmodifiable map")
    void shouldValidateAndNormalizeEmailMessage() {
        assertThrows(
                NullPointerException.class,
                () -> new EmailMessage("user@example.com", "Diego", null, Map.of())
        );

        EmailMessage withNullParams = new EmailMessage("user@example.com", "Diego", EmailTemplate.PASSWORD_RESET, null);
        assertTrue(withNullParams.params().isEmpty());
        assertThrows(UnsupportedOperationException.class, () -> withNullParams.params().put("k", "v"));

        Map<String, Object> mutable = new HashMap<>();
        mutable.put("code", "123456");
        EmailMessage copied = new EmailMessage("user@example.com", "Diego", EmailTemplate.PASSWORD_RESET, mutable);
        mutable.put("code", "999999");
        assertEquals("123456", copied.params().get("code"));
        assertThrows(UnsupportedOperationException.class, () -> copied.params().put("other", "x"));
    }
}
