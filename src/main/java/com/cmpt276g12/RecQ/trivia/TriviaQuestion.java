package com.cmpt276g12.RecQ.trivia;

import java.util.List;

public record TriviaQuestion(String question, List<String> answers, String correctAnswer) {}