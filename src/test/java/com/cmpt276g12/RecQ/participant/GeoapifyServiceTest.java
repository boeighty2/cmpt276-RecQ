package com.cmpt276g12.RecQ.participant;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class GeoapifyServiceTest {

    private final GeoapifyService service =
            new GeoapifyService(
                    "test-key",
                    "http://localhost:9999"
            );

    // Build sample Geoapify facility data without calling the API
    private Map<String, Object> facility(
            String name,
            String address,
            double distance,
            String sports) {

        return Map.of(
                "properties", Map.of(
                        "name", name,
                        "formatted", address,
                        "distance", distance,
                        "datasource", Map.of(
                                "raw", Map.of(
                                        "sport", sports
                                )
                        )
                )
        );
    }

    // AT-01: Parse facility name, address and distance
    @Test
    void parsesFacilityInformationCorrectly() {

        Map<String, Object> response = Map.of(
                "features", List.of(
                        facility(
                                "Test Sports Centre",
                                "123 Test Street",
                                1500,
                                "badminton"
                        )
                )
        );

        List<NearbyFacility> results =
                service.parseFacilities(response, "Badminton");

        assertEquals(1, results.size());

        NearbyFacility result = results.get(0);

        assertEquals("Test Sports Centre", result.name());
        assertEquals("123 Test Street", result.address());
        assertEquals(1.5, result.distanceKm(), 0.001);
        assertTrue(result.sportMatch());
    }

    // AT-02: Match sports regardless of case and whitespace
    @Test
    void matchesSelectedSportCorrectly() {

        Map<String, Object> response = Map.of(
                "features", List.of(
                        facility(
                                "Sports Complex",
                                "Test Address",
                                500,
                                "basketball; badminton;volleyball"
                        )
                )
        );

        List<NearbyFacility> results =
                service.parseFacilities(response, " BADMINTON ");

        assertEquals(1, results.size());
        assertTrue(results.get(0).sportMatch());
    }

    // AT-03: Exclude facilities explicitly listed for other sports
    @Test
    void excludesFacilitiesForOtherSports() {

        Map<String, Object> response = Map.of(
                "features", List.of(
                        facility(
                                "Swimming Centre",
                                "Address A",
                                500,
                                "swimming"
                        ),
                        facility(
                                "Badminton Centre",
                                "Address B",
                                1000,
                                "badminton"
                        )
                )
        );

        List<NearbyFacility> results =
                service.parseFacilities(response, "Badminton");

        assertEquals(1, results.size());
        assertEquals("Badminton Centre", results.get(0).name());
    }

    // AT-04: Keep facilities with unverified sport information
    @Test
    void retainsFacilitiesWithUnknownSports() {

        Map<String, Object> response = Map.of(
                "features", List.of(
                        facility(
                                "Community Centre",
                                "Test Address",
                                1000,
                                ""
                        )
                )
        );

        List<NearbyFacility> results =
                service.parseFacilities(response, "Pickleball");

        assertEquals(1, results.size());
        assertFalse(results.get(0).sportMatch());
    }

    // AT-05: Prioritize matching sports before distance
    @Test
    void prioritizesMatchingFacilities() {

        Map<String, Object> response = Map.of(
                "features", List.of(
                        facility(
                                "Unknown Sports Centre",
                                "Address A",
                                200,
                                ""
                        ),
                        facility(
                                "Matching Sports Centre",
                                "Address B",
                                2000,
                                "basketball"
                        )
                )
        );

        List<NearbyFacility> results =
                service.parseFacilities(response, "Basketball");

        assertEquals(2, results.size());

        assertEquals(
                "Matching Sports Centre",
                results.get(0).name()
        );

        assertTrue(results.get(0).sportMatch());
        assertFalse(results.get(1).sportMatch());
    }

    // AT-06: Sort facilities by distance
    @Test
    void sortsFacilitiesByDistance() {

        Map<String, Object> response = Map.of(
                "features", List.of(
                        facility("Far", "Address A", 3000, ""),
                        facility("Near", "Address B", 500, ""),
                        facility("Middle", "Address C", 1500, "")
                )
        );

        List<NearbyFacility> results =
                service.parseFacilities(response, "");

        assertEquals("Near", results.get(0).name());
        assertEquals("Middle", results.get(1).name());
        assertEquals("Far", results.get(2).name());
    }

    // AT-07: Return a maximum of five facilities
    @Test
    void limitsResultsToFiveFacilities() {

        List<Map<String, Object>> features = new ArrayList<>();

        for (int i = 1; i <= 8; i++) {

            features.add(
                    facility(
                            "Facility " + i,
                            "Test Address",
                            i * 100,
                            ""
                    )
            );
        }

        List<NearbyFacility> results =
                service.parseFacilities(
                        Map.of("features", features),
                        ""
                );

        assertEquals(5, results.size());
        assertEquals("Facility 1", results.get(0).name());
        assertEquals("Facility 5", results.get(4).name());
    }

    // AT-08: All Sports does not exclude specific sports
    @Test
    void supportsAllSportsSelection() {

        Map<String, Object> response = Map.of(
                "features", List.of(
                        facility(
                                "Swimming Centre",
                                "Address A",
                                500,
                                "swimming"
                        ),
                        facility(
                                "Climbing Centre",
                                "Address B",
                                1000,
                                "climbing"
                        ),
                        facility(
                                "Sports Hall",
                                "Address C",
                                1500,
                                "basketball"
                        )
                )
        );

        List<NearbyFacility> results =
                service.parseFacilities(response, "");

        assertEquals(3, results.size());

        assertTrue(
                results.stream()
                        .noneMatch(NearbyFacility::sportMatch)
        );
    }

    // AT-09: Handle empty search results
    @Test
    void handlesEmptyResults() {

        List<NearbyFacility> results =
                service.parseFacilities(
                        Map.of("features", List.of()),
                        "Badminton"
                );

        assertTrue(results.isEmpty());
    }

    // AT-10: Reject invalid API responses
    @Test
    void rejectsInvalidResponses() {

        assertThrows(
                IllegalStateException.class,
                () -> service.parseFacilities(null, "Badminton")
        );

        assertThrows(
                IllegalStateException.class,
                () -> service.parseFacilities(
                        Map.of("invalid", "response"),
                        "Badminton"
                )
        );
    }

    // AT-11: Skip unnamed facilities
    @Test
    void skipsUnnamedFacilities() {

        Map<String, Object> response = Map.of(
                "features", List.of(
                        facility("", "Address A", 500, ""),
                        facility(
                                "Valid Facility",
                                "Address B",
                                1000,
                                ""
                        )
                )
        );

        List<NearbyFacility> results =
                service.parseFacilities(response, "");

        assertEquals(1, results.size());
        assertEquals("Valid Facility", results.get(0).name());
    }

    // AT-12: Skip facilities with invalid distances
    @Test
    void skipsInvalidDistances() {

        Map<String, Object> response = Map.of(
                "features", List.of(
                        facility("Negative", "Address", -100, ""),
                        facility("Too Far", "Address", 6000, ""),
                        facility("Invalid", "Address", Double.NaN, ""),
                        facility("Valid", "Address", 1000, "")
                )
        );

        List<NearbyFacility> results =
                service.parseFacilities(response, "");

        assertEquals(1, results.size());
        assertEquals("Valid", results.get(0).name());
    }

    // AT-13: Provide a fallback for missing addresses
    @Test
    void handlesMissingAddress() {

        Map<String, Object> response = Map.of(
                "features", List.of(
                        facility(
                                "Sports Centre",
                                "",
                                1000,
                                ""
                        )
                )
        );

        List<NearbyFacility> results =
                service.parseFacilities(response, "");

        assertEquals(1, results.size());

        assertEquals(
                "Address unavailable",
                results.get(0).address()
        );
    }

    // AT-14: Handle missing API key without contacting Geoapify
    @Test
    void rejectsMissingApiKey() {

        GeoapifyService unconfiguredService =
                new GeoapifyService(
                        "",
                        "http://localhost:9999"
                );

        IllegalStateException exception = assertThrows(
                IllegalStateException.class,
                () -> unconfiguredService
                        .findNearbyFacilities("Badminton")
        );

        assertEquals(
                "Nearby facility search is not configured.",
                exception.getMessage()
        );
    }

    // AT-22: Reuse cached data for repeated searches
    @Test
    void reusesCachedResponse() {

        int[] requestCount = {0};

        GeoapifyService cachedService =
                new GeoapifyService(
                        "test-key",
                        "http://localhost:9999"
                ) {
                    @Override
                    Map<?, ?> fetchPlaces() {

                        requestCount[0]++;

                        return Map.of(
                                "features", List.of(
                                        facility(
                                                "Sports Centre",
                                                "Test Address",
                                                1000,
                                                "badminton"
                                        )
                                )
                        );
                    }
                };

        List<NearbyFacility> first =
                cachedService.findNearbyFacilities("Badminton");

        List<NearbyFacility> second =
                cachedService.findNearbyFacilities("Badminton");

        assertEquals(1, first.size());
        assertEquals(first, second);
        assertEquals(1, requestCount[0]);
    }

    // AT-23: Reuse cached data across different sport selections
    @Test
    void sharesCacheAcrossSports() {

        int[] requestCount = {0};

        GeoapifyService cachedService =
                new GeoapifyService(
                        "test-key",
                        "http://localhost:9999"
                ) {
                    @Override
                    Map<?, ?> fetchPlaces() {

                        requestCount[0]++;

                        return Map.of(
                                "features", List.of(
                                        facility(
                                                "Badminton Centre",
                                                "Address A",
                                                1000,
                                                "badminton"
                                        ),
                                        facility(
                                                "Basketball Centre",
                                                "Address B",
                                                2000,
                                                "basketball"
                                        )
                                )
                        );
                    }
                };

        List<NearbyFacility> badminton =
                cachedService.findNearbyFacilities("Badminton");

        List<NearbyFacility> basketball =
                cachedService.findNearbyFacilities("Basketball");

        assertEquals(1, badminton.size());
        assertEquals(1, basketball.size());

        assertEquals(
                "Badminton Centre",
                badminton.get(0).name()
        );

        assertEquals(
                "Basketball Centre",
                basketball.get(0).name()
        );

        assertEquals(1, requestCount[0]);
    }

    // AT-24: Do not cache failed API requests
    @Test
    void doesNotCacheFailedRequests() {

        int[] requestCount = {0};

        GeoapifyService cachedService =
                new GeoapifyService(
                        "test-key",
                        "http://localhost:9999"
                ) {
                    @Override
                    Map<?, ?> fetchPlaces() {

                        requestCount[0]++;

                        if (requestCount[0] == 1) {
                            throw new IllegalStateException(
                                    "Simulated API failure"
                            );
                        }

                        return Map.of(
                                "features", List.of(
                                        facility(
                                                "Sports Centre",
                                                "Test Address",
                                                1000,
                                                "badminton"
                                        )
                                )
                        );
                    }
                };

        assertThrows(
                IllegalStateException.class,
                () -> cachedService.findNearbyFacilities("Badminton")
        );

        List<NearbyFacility> results =
                cachedService.findNearbyFacilities("Badminton");

        assertEquals(1, results.size());

        cachedService.findNearbyFacilities("Badminton");

        assertEquals(2, requestCount[0]);
    }

    // AT-25: Do not cache invalid API responses
    @Test
    void doesNotCacheInvalidResponses() {

        int[] requestCount = {0};

        GeoapifyService cachedService =
                new GeoapifyService(
                        "test-key",
                        "http://localhost:9999"
                ) {
                    @Override
                    Map<?, ?> fetchPlaces() {

                        requestCount[0]++;

                        if (requestCount[0] == 1) {
                            return Map.of("invalid", "response");
                        }

                        return Map.of("features", List.of());
                    }
                };

        assertThrows(
                IllegalStateException.class,
                () -> cachedService.findNearbyFacilities("")
        );

        assertTrue(
                cachedService.findNearbyFacilities("").isEmpty()
        );

        assertTrue(
                cachedService.findNearbyFacilities("").isEmpty()
        );

        assertEquals(2, requestCount[0]);
    }
}