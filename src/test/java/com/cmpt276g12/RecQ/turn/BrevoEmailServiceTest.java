package com.cmpt276g12.RecQ.turn;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.test.web.client.MockRestServiceServer;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.header;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.jsonPath;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.method;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withStatus;
import org.springframework.web.client.RestClient;

class BrevoEmailServiceTest {

    private MockRestServiceServer server;
    private BrevoEmailService service;

    @BeforeEach
    void setUp() {

        RestClient.Builder builder = RestClient.builder()
                .baseUrl("https://api.brevo.com/v3");

        server = MockRestServiceServer.bindTo(builder).build();

        service = new BrevoEmailService(
                "test-api-key",
                "sender@example.com",
                builder.build());
    }

    @Test
    void shouldSendTurnNotification() {

        server.expect(requestTo(
                "https://api.brevo.com/v3/smtp/email"))
                .andExpect(method(HttpMethod.POST))
                .andExpect(header("api-key", "test-api-key"))
                .andExpect(jsonPath("$.sender.email")
                        .value("sender@example.com"))
                .andExpect(jsonPath("$.to[0].email")
                        .value("user@example.com"))
                .andRespond(withStatus(HttpStatus.CREATED));

        assertTrue(service.sendTurnNotification(
                "user@example.com"));

        server.verify();
    }

    @Test
    void shouldHandleUnauthorizedResponse() {

        server.expect(requestTo(
                "https://api.brevo.com/v3/smtp/email"))
                .andRespond(withStatus(HttpStatus.UNAUTHORIZED));

        assertFalse(service.sendTurnNotification(
                "user@example.com"));

        server.verify();
    }

    @Test
    void shouldRejectMissingRecipient() {

        assertFalse(service.sendTurnNotification(""));

        server.verify();
    }

    @Test
    void shouldRejectMissingApiKey() {

        BrevoEmailService unconfiguredService =
                new BrevoEmailService(
                        "",
                        "sender@example.com",
                        RestClient.create());

        assertFalse(unconfiguredService.sendTurnNotification(
                "user@example.com"));
    }
}