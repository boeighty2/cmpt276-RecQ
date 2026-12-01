package com.cmpt276g12.RecQ.trivia;

import org.junit.jupiter.api.Test;

import java.nio.charset.StandardCharsets;
import java.util.Base64;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

class TriviaServiceTest {

    private static String b64(String s) {
        return Base64.getEncoder().encodeToString(s.getBytes(StandardCharsets.UTF_8));
    }

    @Test
    void parsesAndDecodesAQuestion() {
        Map<String, Object> body = Map.of("response_code", 0, "results", List.of(Map.of(
                "question", b64("How many players on a basketball team?"),
                "correct_answer", b64("5"),
                "incorrect_answers", List.of(b64("4"), b64("6"), b64("7")))));

        TriviaQuestion q = TriviaService.parse(body).orElseThrow();

        assertEquals("How many players on a basketball team?", q.question());
        assertEquals("5", q.correctAnswer());
        assertEquals(4, q.answers().size());
    }
}