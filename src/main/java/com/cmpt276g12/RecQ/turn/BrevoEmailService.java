package com.cmpt276g12.RecQ.turn;

import java.util.List;
import java.util.Map;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.MediaType;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;

@Service
public class BrevoEmailService {

    private static final Logger logger =
            LoggerFactory.getLogger(BrevoEmailService.class);

    private final RestClient restClient;
    private final String apiKey;
    private final String senderEmail;

    @Autowired
    public BrevoEmailService(
            @Value("${BREVO_API_KEY:}") String apiKey,
            @Value("${BREVO_SENDER_EMAIL:}") String senderEmail) {

        this(apiKey, senderEmail, createRestClient());
    }

    BrevoEmailService(
            String apiKey,
            String senderEmail,
            RestClient restClient) {

        this.apiKey = apiKey;
        this.senderEmail = senderEmail;
        this.restClient = restClient;
    }

    private static RestClient createRestClient() {

        SimpleClientHttpRequestFactory factory =
                new SimpleClientHttpRequestFactory();

        factory.setConnectTimeout(5000);
        factory.setReadTimeout(5000);

        return RestClient.builder()
                .baseUrl("https://api.brevo.com/v3")
                .requestFactory(factory)
                .build();
    }

    public boolean sendTurnNotification(String recipientEmail) {

        if (apiKey.isBlank() || senderEmail.isBlank()
                || recipientEmail == null
                || recipientEmail.isBlank()) {

            logger.warn("Email notification configuration is missing.");
            return false;
        }

        Map<String, Object> body = Map.of(
                "sender", Map.of(
                        "name", "SFU RecQ",
                        "email", senderEmail),
                "to", List.of(
                        Map.of("email", recipientEmail)),
                "subject", "SFU RecQ - It's your turn!",
                "textContent",
                        "Your turn is ready. Please return to the "
                        + "recreation desk within 3 minutes."
        );

        try {
            restClient.post()
                    .uri("/smtp/email")
                    .header("api-key", apiKey)
                    .contentType(MediaType.APPLICATION_JSON)
                    .body(body)
                    .retrieve()
                    .toBodilessEntity();

            return true;

        } catch (RestClientException e) {
            logger.warn("Email notification failed: {}",
                    e.getClass().getSimpleName());
            return false;
        }
    }
}