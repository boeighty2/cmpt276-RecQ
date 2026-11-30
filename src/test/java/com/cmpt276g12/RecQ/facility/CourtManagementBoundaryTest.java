package com.cmpt276g12.RecQ.facility;

import jakarta.persistence.EntityManager;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.NoSuchElementException;

import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest(properties = {
    "spring.datasource.url=jdbc:h2:mem:recq-epic3-boundary;DB_CLOSE_DELAY=-1",
    "spring.datasource.username=sa",
    "spring.datasource.password=",
    "spring.jpa.hibernate.ddl-auto=create-drop",
    "recq.demo.seed=false"
})
@Transactional
class CourtManagementBoundaryTest {
    @Autowired CourtService service;
    @Autowired CourtRepository courts;
    @Autowired SportRunRepository runs;
    @Autowired EntityManager entityManager;

    @Test
    void acceptsMinimumAndMaximumCourtCounts() {
        service.createSport("Gym A", "Badminton", 1);
        service.createSport("Gym A", "Basketball", 30);
        flushAndClear();
        assertEquals(1, courtsFor("Gym A", "Badminton").size());
        assertEquals(30, courtsFor("Gym A", "Basketball").size());
    }

    @Test
    void addsThirtiethCourtWhenSportHasTwentyNine() {
        var original = service.createSport("Gym A", "Badminton", 29);
        Court added = service.addSportCourt(original.get(0).getId());
        Long addedId = added.getId();
        flushAndClear();
        assertEquals(30, courtsFor("Gym A", "Badminton").size());
        assertEquals("Court 30", courts.findById(addedId).orElseThrow().getCourtName());
    }

    @Test
    void rejectsAddingCourtBeyondThirty() {
        var original = service.createSport("Gym A", "Badminton", 30);
        Long anchorId = original.get(0).getId();
        flushAndClear();
        assertThrows(IllegalArgumentException.class, () -> service.addSportCourt(anchorId));
        assertEquals(30, courtsFor("Gym A", "Badminton").size());
    }

    @Test
    void rejectsDeletingLastCourt() {
        Long courtId = service.createSport("Gym A", "Badminton", 1).get(0).getId();
        flushAndClear();
        assertThrows(IllegalArgumentException.class, () -> service.removeSportCourt(courtId));
        assertTrue(courts.existsById(courtId));
        assertEquals(1, courtsFor("Gym A", "Badminton").size());
    }

    @Test
    void deletingAvailableCourtPreservesOtherCourts() {
        var original = service.createSport("Gym A", "Badminton", 2);
        Long removedId = original.get(0).getId();
        Long remainingId = original.get(1).getId();
        Long otherSportId = service.createSport("Gym A", "Basketball", 1).get(0).getId();
        Long otherVenueId = service.createSport("Gym B", "Badminton", 1).get(0).getId();
        service.removeSportCourt(removedId);
        flushAndClear();
        assertFalse(courts.existsById(removedId));
        assertEquals(List.of(remainingId), courtsFor("Gym A", "Badminton").stream().map(Court::getId).toList());
        assertTrue(courts.existsById(otherSportId));
        assertTrue(courts.existsById(otherVenueId));
    }

    @Test
    void rejectsDeletingOccupiedCourtAndPreservesItsStatus() {
        var original = service.createSport("Gym A", "Badminton", 2);
        Long occupiedId = original.get(0).getId();
        service.setSportOpen("Gym A", "Badminton", true);
        service.updateStatus(occupiedId, CourtStatus.OCCUPIED);
        flushAndClear();
        assertThrows(IllegalArgumentException.class, () -> service.removeSportCourt(occupiedId));
        assertEquals(2, courtsFor("Gym A", "Badminton").size());
        assertEquals(CourtStatus.OCCUPIED, courts.findById(occupiedId).orElseThrow().getStatus());
    }

    @Test
    void canDeleteClosedCourtWhenAnotherCourtRemains() {
        var original = service.createSport("Gym A", "Badminton", 2);
        Long removedId = original.get(0).getId();
        Long remainingId = original.get(1).getId();
        service.updateStatus(removedId, CourtStatus.CLOSED);
        service.removeSportCourt(removedId);
        flushAndClear();
        assertFalse(courts.existsById(removedId));
        assertEquals(List.of(remainingId), courtsFor("Gym A", "Badminton").stream().map(Court::getId).toList());
    }

    @Test
    void rejectsAddingOrDeletingCourtWithUnknownId() {
        Long courtId = service.createSport("Gym A", "Badminton", 1).get(0).getId();
        flushAndClear();
        assertThrows(NoSuchElementException.class, () -> service.addSportCourt(-1L));
        assertThrows(NoSuchElementException.class, () -> service.removeSportCourt(-1L));
        assertEquals(List.of(courtId), courtsFor("Gym A", "Badminton").stream().map(Court::getId).toList());
    }

    @Test
    void addingCourtReusesFirstAvailableCourtNumber() {
        var original = service.createSport("Gym A", "Badminton", 3);
        Long anchorId = original.get(0).getId();
        Long removedId = original.get(1).getId();
        service.removeSportCourt(removedId);
        Court added = service.addSportCourt(anchorId);
        Long addedId = added.getId();
        flushAndClear();
        assertFalse(courts.existsById(removedId));
        assertEquals("Court 2", courts.findById(addedId).orElseThrow().getCourtName());
        assertEquals(List.of("Court 1", "Court 2", "Court 3"),
            courtsFor("Gym A", "Badminton").stream().map(Court::getCourtName).toList());
    }

    @Test
    void addedCourtInheritsClosedSport() {
        Long anchorId = service.createSport("Gym A", "Badminton", 1).get(0).getId();
        Long addedId = service.addSportCourt(anchorId).getId();
        flushAndClear();
        Court added = courts.findById(addedId).orElseThrow();
        assertFalse(added.isSportOpen());
        assertEquals(CourtStatus.AVAILABLE, added.getStatus());
        assertEquals("Gym A", added.getGymName());
        assertEquals("Badminton", added.getSportName());
    }

    @Test
    void addedCourtInheritsOpenSportWithoutChangingExistingCourtStatus() {
        Long anchorId = service.createSport("Gym A", "Badminton", 1).get(0).getId();
        service.setSportOpen("Gym A", "Badminton", true);
        service.updateStatus(anchorId, CourtStatus.OCCUPIED);
        Long addedId = service.addSportCourt(anchorId).getId();
        flushAndClear();
        Court added = courts.findById(addedId).orElseThrow();
        assertTrue(added.isSportOpen());
        assertEquals(CourtStatus.AVAILABLE, added.getStatus());
        assertEquals(CourtStatus.OCCUPIED, courts.findById(anchorId).orElseThrow().getStatus());
    }

    @Test
    void deletingClosedSportPreservesOperationHistory() {
        Long courtId = service.createSport("Gym A", "Badminton", 1).get(0).getId();
        service.setSportOpen("Gym A", "Badminton", true);
        Long runId = service.activeRunId("Gym A", "Badminton");
        assertNotNull(runId);
        service.setSportOpen("Gym A", "Badminton", false);
        flushAndClear();
        var closedAt = runs.findById(runId).orElseThrow().getClosedAt();
        assertNotNull(closedAt);
        service.deleteSport("Gym A", "Badminton");
        flushAndClear();
        assertFalse(courts.existsById(courtId));
        SportRun run = runs.findById(runId).orElseThrow();
        assertEquals("Gym A", run.getGymName());
        assertEquals("Badminton", run.getSportName());
        assertEquals(closedAt, run.getClosedAt());
    }

    @Test
    void deletingClosedVenuePreservesOperationHistory() {
        Long courtId = service.createSport("Gym A", "Badminton", 1).get(0).getId();
        service.setSportOpen("Gym A", "Badminton", true);
        Long runId = service.activeRunId("Gym A", "Badminton");
        assertNotNull(runId);
        service.setSportOpen("Gym A", "Badminton", false);
        flushAndClear();
        var closedAt = runs.findById(runId).orElseThrow().getClosedAt();
        assertNotNull(closedAt);
        service.deleteVenue("Gym A");
        flushAndClear();
        assertFalse(courts.existsById(courtId));
        SportRun run = runs.findById(runId).orElseThrow();
        assertEquals("Gym A", run.getGymName());
        assertEquals("Badminton", run.getSportName());
        assertEquals(closedAt, run.getClosedAt());
    }

    private List<Court> courtsFor(String gym, String sport) {
        return service.listCourts().stream()
            .filter(court -> gym.equals(court.getGymName()) && sport.equals(court.getSportName()))
            .toList();
    }

    private void flushAndClear() {
        entityManager.flush();
        entityManager.clear();
    }
}
