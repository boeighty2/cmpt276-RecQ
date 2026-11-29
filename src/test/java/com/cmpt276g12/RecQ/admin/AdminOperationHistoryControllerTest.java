package com.cmpt276g12.RecQ.admin;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.doReturn;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import com.cmpt276g12.RecQ.facility.SportRun;
import com.cmpt276g12.RecQ.facility.SportRunRepository;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.ui.ExtendedModelMap;
import org.springframework.web.server.ResponseStatusException;

class AdminOperationHistoryControllerTest {
    private SportRunRepository repository;
    private AdminOperationHistoryController controller;
    private MockHttpServletRequest staff;

    @BeforeEach
    void setup() {
        repository = mock(SportRunRepository.class);
        controller = new AdminOperationHistoryController(repository, new StaffRoleGuard(),
            Clock.fixed(Instant.parse("2025-11-29T03:30:00Z"), ZoneOffset.UTC));
        staff = new MockHttpServletRequest();
        MockHttpSession session = new MockHttpSession();
        session.setAttribute("role", "STAFF");
        staff.setSession(session);
    }

    @Test
    void showsNewestFirstAndFormatsCompletedDuration() {
        doReturn(List.of(
            run(1L, "Gym A", "Badminton", "2025-11-27T18:00:00Z", "2025-11-27T22:30:00Z"),
            run(2L, "Gym B", "Basketball", "2025-11-28T18:00:00Z", null))).when(repository).findAll();
        var model = new ExtendedModelMap();
        assertEquals("admin/operation-history", controller.history(staff, "all", "", "", "", model));
        assertEquals(List.of(
            new AdminOperationHistoryController.HistoryRecord("Gym B", "Basketball",
                "Nov 28, 2025", "10:00 AM PST", "Still open", "—", false),
            new AdminOperationHistoryController.HistoryRecord("Gym A", "Badminton",
                "Nov 27, 2025", "10:00 AM PST", "2:30 PM PST", "4h 30m", true)),
            model.get("records"));
    }

    @Test
    void filtersByVenueAndVancouverOpeningDate() {
        doReturn(List.of(
            run(1L, "Gym A", "Badminton", "2025-11-28T03:00:00Z", "2025-11-28T09:00:00Z"),
            run(2L, "Gym B", "Basketball", "2025-11-28T03:00:00Z", null),
            run(3L, "Gym A", "Volleyball", "2025-11-28T18:00:00Z", null))).when(repository).findAll();
        var model = new ExtendedModelMap();
        controller.history(staff, "custom", "Gym A", "2025-11-27", "2025-11-27", model);
        assertEquals(List.of(new AdminOperationHistoryController.HistoryRecord("Gym A", "Badminton",
            "Nov 27, 2025", "7:00 PM PST", "Nov 28, 2025, 1:00 AM PST", "6h", true)),
            model.get("records"));
        assertEquals(List.of("Gym A", "Gym B"), model.get("venues"));
        assertEquals("2025-11-27", model.get("fromDate"));
        assertEquals("2025-11-27", model.get("toDate"));
    }

    @Test
    void emptyHistoryIsSupported() {
        when(repository.findAll()).thenReturn(List.of());
        var model = new ExtendedModelMap();
        controller.history(staff, "all", "", "", "", model);
        assertEquals(List.of(), model.get("records"));
        assertEquals(List.of(), model.get("venues"));
        assertEquals("all", model.get("selectedRange"));
    }

    @Test
    void participantAndUnauthenticatedRequestsAreRejectedBeforeReadingHistory() {
        var request = new MockHttpServletRequest();
        assertEquals(HttpStatus.FORBIDDEN, assertThrows(ResponseStatusException.class,
            () -> controller.history(request, "all", "", "", "", new ExtendedModelMap())).getStatusCode());
        var session = new MockHttpSession();
        session.setAttribute("role", "PARTICIPANT");
        request.setSession(session);
        assertEquals(HttpStatus.FORBIDDEN, assertThrows(ResponseStatusException.class,
            () -> controller.history(request, "all", "", "", "", new ExtendedModelMap())).getStatusCode());
        verifyNoInteractions(repository);
    }

    @Test
    void lastSevenDaysIncludesTodayAndSixPreviousDays() {
        doReturn(List.of(
            run(1L, "Gym A", "Today", "2025-11-29T03:00:00Z", null),
            run(2L, "Gym A", "First day", "2025-11-22T08:00:00Z", null),
            run(3L, "Gym A", "Too early", "2025-11-22T07:59:59Z", null),
            run(4L, "Gym A", "Tomorrow", "2025-11-29T08:00:00Z", null))).when(repository).findAll();
        var model = new ExtendedModelMap();
        controller.history(staff, "7", "", "", "", model);
        assertEquals(List.of("Today", "First day"), sports(model));
    }

    @Test
    void lastThirtyDaysIncludesBothBoundariesAndRespectsVenue() {
        doReturn(List.of(
            run(1L, "Gym A", "Today", "2025-11-28T18:00:00Z", null),
            run(2L, "Gym A", "First day", "2025-10-30T07:00:00Z", null),
            run(3L, "Gym A", "Too early", "2025-10-30T06:59:59Z", null),
            run(4L, "Gym B", "Other venue", "2025-11-28T18:00:00Z", null))).when(repository).findAll();
        var model = new ExtendedModelMap();
        controller.history(staff, "30", "Gym A", "", "", model);
        assertEquals(List.of("Today", "First day"), sports(model));
    }

    @Test
    void customRangeIncludesBothDates() {
        doReturn(List.of(
            run(1L, "Gym A", "First day", "2025-11-20T08:00:00Z", null),
            run(2L, "Gym A", "Last day", "2025-11-23T07:59:59Z", null),
            run(3L, "Gym A", "Too early", "2025-11-20T07:59:59Z", null),
            run(4L, "Gym A", "Too late", "2025-11-23T08:00:00Z", null))).when(repository).findAll();
        var model = new ExtendedModelMap();
        controller.history(staff, "custom", "", "2025-11-20", "2025-11-22", model);
        assertEquals(List.of("Last day", "First day"), sports(model));
    }

    @Test
    void invalidRangesDoNotReturnRecords() {
        doReturn(List.of(run(1L, "Gym A", "Badminton", "2025-11-28T18:00:00Z", null)))
            .when(repository).findAll();
        for (String[] dates : List.of(new String[]{"2025-11-28", "2025-11-01"},
                new String[]{"", "2025-11-28"}, new String[]{"invalid", "2025-11-28"})) {
            var model = new ExtendedModelMap();
            controller.history(staff, "custom", "", dates[0], dates[1], model);
            assertNotNull(model.get("rangeError"));
            assertEquals(List.of(), model.get("records"));
        }
        var model = new ExtendedModelMap();
        controller.history(staff, "unknown", "", "", "", model);
        assertNotNull(model.get("rangeError"));
        assertEquals(List.of(), model.get("records"));
    }

    private List<String> sports(ExtendedModelMap model) {
        return ((List<?>) model.get("records")).stream()
            .map(AdminOperationHistoryController.HistoryRecord.class::cast)
            .map(AdminOperationHistoryController.HistoryRecord::sport).toList();
    }

    private SportRun run(long id, String gym, String sport, String opened, String closed) {
        SportRun run = mock(SportRun.class);
        when(run.getId()).thenReturn(id);
        when(run.getGymName()).thenReturn(gym);
        when(run.getSportName()).thenReturn(sport);
        when(run.getOpenedAt()).thenReturn(Instant.parse(opened));
        when(run.getClosedAt()).thenReturn(closed == null ? null : Instant.parse(closed));
        return run;
    }
}
