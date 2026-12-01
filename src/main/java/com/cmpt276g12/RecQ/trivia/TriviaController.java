package com.cmpt276g12.RecQ.trivia;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;
import java.util.Optional;

@RestController
public class TriviaController {

    private final TriviaService trivia;

    public TriviaController(TriviaService trivia) {
        this.trivia = trivia;
    }

    @GetMapping("/api/trivia")
    public ResponseEntity<Object> question() {
        Optional<TriviaQuestion> q = trivia.fetchQuestion();
        if (q.isEmpty()) {
            return ResponseEntity.status(HttpStatus.SERVICE_UNAVAILABLE)
                    .body(Map.of("error", "Trivia is unavailable right now"));
        }
        return ResponseEntity.ok(q.get());
    }
}