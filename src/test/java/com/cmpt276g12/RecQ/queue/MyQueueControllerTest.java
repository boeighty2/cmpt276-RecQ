package com.cmpt276g12.RecQ.queue;

import com.cmpt276g12.RecQ.auth.model.Role;
import com.cmpt276g12.RecQ.auth.repository.AppUserRepository;
import com.cmpt276g12.RecQ.auth.service.RegistrationService;
import com.cmpt276g12.RecQ.facility.CourtService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@Transactional
class MyQueueControllerTest {

    @Autowired MockMvc mvc;
    @Autowired CourtService courtService;
    @Autowired QueueService queueService;
    @Autowired RegistrationService registration;
    @Autowired AppUserRepository users;

    private Long openSport(String gym, String... usernames) {
        courtService.createSport(gym, "Badminton", 2);
        courtService.setSportOpen(gym, "Badminton", true);
        for (String u : usernames) {
            registration.register(u + "@example.com", u, "password123", Role.USER, "");
        }
        return courtService.activeRunId(gym, "Badminton");
    }

    private Long id(String username) {
        return users.findByUsernameIgnoreCase(username).orElseThrow().getId();
    }

    @Test
    void mineRequiresLogin() throws Exception {
        mvc.perform(get("/api/queue/mine")).andExpect(status().isUnauthorized());
    }

    @Test
    void mineShowsMyPosition() throws Exception {
        Long run = openSport("Mine Gym", "alice", "bob");
        queueService.joinQueue(run, id("alice"));
        queueService.joinQueue(run, id("bob"));

        mvc.perform(get("/api/queue/mine").with(user("bob")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].gym").value("Mine Gym"))
                .andExpect(jsonPath("$[0].position").value(2))
                .andExpect(jsonPath("$[0].waitingCount").value(2));
    }

    @Test
    void cannotLeaveSomeoneElsesEntry() throws Exception {
        Long run = openSport("Leave Gym", "alice", "bob");
        QueueEntry aliceEntry = queueService.joinQueue(run, id("alice"));

        mvc.perform(post("/api/queue/entries/" + aliceEntry.getId() + "/leave").with(user("bob")))
                .andExpect(status().isForbidden());
    }

    @Test
    void canLeaveOwnEntry() throws Exception {
        Long run = openSport("Leave Gym 2", "alice");
        QueueEntry entry = queueService.joinQueue(run, id("alice"));

        mvc.perform(post("/api/queue/entries/" + entry.getId() + "/leave").with(user("alice")))
                .andExpect(status().isNoContent());
        mvc.perform(get("/api/queue/mine").with(user("alice")))
                .andExpect(jsonPath("$").isEmpty());
    }
}