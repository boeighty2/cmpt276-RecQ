package com.cmpt276g12.RecQ.queue;

import com.cmpt276g12.RecQ.auth.model.AppUser;
import com.cmpt276g12.RecQ.auth.repository.AppUserRepository;
import com.cmpt276g12.RecQ.facility.SportRun;
import com.cmpt276g12.RecQ.facility.SportRunRepository;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

import java.security.Principal;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.NoSuchElementException;

@RestController
@RequestMapping("/api/queue")
public class MyQueueController {

    private final QueueService queueService;
    private final AppUserRepository users;
    private final SportRunRepository runs;

    public MyQueueController(QueueService queueService, AppUserRepository users,
                             SportRunRepository runs) {
        this.queueService = queueService;
        this.users = users;
        this.runs = runs;
    }

    public record MyQueue(Long entryId, String gym, String sport, QueueStatus status,
                          int position, long waitingCount) {}

    // the logged-in participants active queues
    @GetMapping("/mine")
    public List<MyQueue> mine(Principal principal) {
        AppUser me = currentUser(principal);
        List<MyQueue> result = new ArrayList<>();
        for (QueueEntry e : queueService.getActiveEntriesForUser(me.getId())) {
            SportRun run = runs.findById(e.getSportRunId()).orElse(null);
            if (run == null) {
                continue;
            }
            result.add(new MyQueue(e.getId(), run.getGymName(), run.getSportName(), e.getStatus(),
                    queueService.getPosition(e.getSportRunId(), me.getId()),
                    queueService.getWaitingCount(e.getSportRunId())));
        }
        return result;
    }

    // participants can only leave their own entry
    @PostMapping("/entries/{entryId}/leave")
    public ResponseEntity<Void> leave(@PathVariable Long entryId, Principal principal) {
        AppUser me = currentUser(principal);
        if (!queueService.getEntry(entryId).getUserId().equals(me.getId())) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "That is not your queue entry");
        }
        queueService.leaveQueue(entryId);
        return ResponseEntity.noContent().build();
    }

    private AppUser currentUser(Principal principal) {
        if (principal == null) {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Please log in");
        }
        return users.findByUsernameIgnoreCase(principal.getName())
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Please log in"));
    }

    @ExceptionHandler(IllegalStateException.class)
    @ResponseStatus(HttpStatus.CONFLICT)
    public Map<String, String> conflict(IllegalStateException ex) {
        return Map.of("error", ex.getMessage());
    }

    @ExceptionHandler(NoSuchElementException.class)
    @ResponseStatus(HttpStatus.NOT_FOUND)
    public Map<String, String> notFound(NoSuchElementException ex) {
        return Map.of("error", ex.getMessage());
    }
}