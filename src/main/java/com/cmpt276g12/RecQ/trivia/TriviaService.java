package com.cmpt276g12.RecQ.trivia;

import org.springframework.core.ParameterizedTypeReference;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestClient;

import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.ArrayList;
import java.util.Base64;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.Optional;

@Service
public class TriviaService {

    private static final String URL = "https://opentdb.com/api.php?amount=1&type=multiple&encode=base64";

    private final RestClient client;

    public TriviaService() {
        SimpleClientHttpRequestFactory factory = new SimpleClientHttpRequestFactory();
        factory.setConnectTimeout(Duration.ofSeconds(3));
        factory.setReadTimeout(Duration.ofSeconds(3));
        this.client = RestClient.builder().requestFactory(factory).build();
    }

    // empty if the API is down or rate limited
    public Optional<TriviaQuestion> fetchQuestion() {
        try {
            Map<String, Object> body = client.get().uri(URL).retrieve()
                    .body(new ParameterizedTypeReference<Map<String, Object>>() {});
            return parse(body);
        } catch (RuntimeException e) {
            return Optional.empty();
        }
    }

    @SuppressWarnings("unchecked")
    static Optional<TriviaQuestion> parse(Map<String, Object> body) {
        if (body == null || !(body.get("response_code") instanceof Number n) || n.intValue() != 0) {
            return Optional.empty();
        }
        Map<String, Object> r = ((List<Map<String, Object>>) body.get("results")).get(0);
        String correct = decode((String) r.get("correct_answer"));
        List<String> answers = new ArrayList<>();
        answers.add(correct);
        for (Object wrong : (List<Object>) r.get("incorrect_answers")) {
            answers.add(decode((String) wrong));
        }
        Collections.shuffle(answers);
        return Optional.of(new TriviaQuestion(decode((String) r.get("question")), answers, correct));
    }

    private static String decode(String s) {
        return new String(Base64.getDecoder().decode(s), StandardCharsets.UTF_8);
    }
}