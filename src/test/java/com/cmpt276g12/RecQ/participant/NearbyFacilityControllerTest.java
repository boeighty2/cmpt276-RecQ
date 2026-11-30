package com.cmpt276g12.RecQ.participant;

import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;

import static org.junit.jupiter.api.Assertions.*;

class NearbyFacilityControllerTest {

    // Create a simulated service without calling Geoapify
    private GeoapifyService createService(
            List<NearbyFacility> facilities) {

        return new GeoapifyService(
                "test-key",
                "http://localhost:9999"
        ) {
            @Override
            public List<NearbyFacility> findNearbyFacilities(
                    String sport) {

                return facilities;
            }
        };
    }

    // AT-15: Return HTTP 200 and nearby facility data
    @Test
    void returnsNearbyFacilitiesSuccessfully() {

        List<NearbyFacility> facilities = List.of(
                new NearbyFacility(
                        "Test Sports Centre",
                        "123 Test Street",
                        1.5,
                        true
                )
        );

        NearbyFacilityController controller =
                new NearbyFacilityController(
                        createService(facilities)
                );

        ResponseEntity<?> response =
                controller.nearbyFacilities("Badminton");

        assertEquals(
                HttpStatus.OK,
                response.getStatusCode()
        );

        assertEquals(
                facilities,
                response.getBody()
        );
    }

    // AT-16: Return HTTP 200 for empty search results
    @Test
    void returnsEmptyResultsSuccessfully() {

        NearbyFacilityController controller =
                new NearbyFacilityController(
                        createService(List.of())
                );

        ResponseEntity<?> response =
                controller.nearbyFacilities("Pickleball");

        assertEquals(
                HttpStatus.OK,
                response.getStatusCode()
        );

        assertEquals(
                List.of(),
                response.getBody()
        );
    }

    // AT-17: Support All Sports selection
    @Test
    void supportsAllSportsSelection() {

        List<NearbyFacility> facilities = List.of(
                new NearbyFacility(
                        "Community Centre",
                        "Test Address",
                        2.0,
                        false
                )
        );

        NearbyFacilityController controller =
                new NearbyFacilityController(
                        createService(facilities)
                );

        ResponseEntity<?> response =
                controller.nearbyFacilities("");

        assertEquals(
                HttpStatus.OK,
                response.getStatusCode()
        );

        assertEquals(
                facilities,
                response.getBody()
        );
    }

    // AT-18: Pass the selected sport to the service
    @Test
    void passesSelectedSportToService() {

        GeoapifyService service =
                new GeoapifyService(
                        "test-key",
                        "http://localhost:9999"
                ) {
                    @Override
                    public List<NearbyFacility> findNearbyFacilities(
                            String sport) {

                        assertEquals("Basketball", sport);

                        return List.of();
                    }
                };

        NearbyFacilityController controller =
                new NearbyFacilityController(service);

        ResponseEntity<?> response =
                controller.nearbyFacilities("Basketball");

        assertEquals(
                HttpStatus.OK,
                response.getStatusCode()
        );
    }

    // AT-19: Reject an invalid sport selection
    @Test
    void rejectsExcessivelyLongSportSelection() {

        NearbyFacilityController controller =
                new NearbyFacilityController(
                        createService(List.of())
                );

        ResponseEntity<?> response =
                controller.nearbyFacilities("A".repeat(101));

        assertEquals(
                HttpStatus.BAD_REQUEST,
                response.getStatusCode()
        );

        assertEquals(
                Map.of("error", "Invalid sport selection."),
                response.getBody()
        );
    }

    // AT-20: Return HTTP 503 when Geoapify is unavailable
    @Test
    void handlesServiceFailure() {

        GeoapifyService failingService =
                new GeoapifyService(
                        "test-key",
                        "http://localhost:9999"
                ) {
                    @Override
                    public List<NearbyFacility> findNearbyFacilities(
                            String sport) {

                        throw new IllegalStateException(
                                "Simulated API failure"
                        );
                    }
                };

        NearbyFacilityController controller =
                new NearbyFacilityController(failingService);

        ResponseEntity<?> response =
                controller.nearbyFacilities("Badminton");

        assertEquals(
                HttpStatus.SERVICE_UNAVAILABLE,
                response.getStatusCode()
        );

        assertEquals(
                Map.of(
                        "error",
                        "Nearby facility search is currently unavailable. "
                        + "Please try again later."
                ),
                response.getBody()
        );
    }

    // AT-21: Return HTTP 503 when the API key is missing
    @Test
    void handlesMissingApiKey() {

        GeoapifyService unconfiguredService =
                new GeoapifyService(
                        "",
                        "http://localhost:9999"
                );

        NearbyFacilityController controller =
                new NearbyFacilityController(
                        unconfiguredService
                );

        ResponseEntity<?> response =
                controller.nearbyFacilities("Badminton");

        assertEquals(
                HttpStatus.SERVICE_UNAVAILABLE,
                response.getStatusCode()
        );

        assertEquals(
                Map.of(
                        "error",
                        "Nearby facility search is currently unavailable. "
                        + "Please try again later."
                ),
                response.getBody()
        );
    }
}