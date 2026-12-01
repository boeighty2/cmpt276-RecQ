package com.cmpt276g12.RecQ.participant;

import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Map;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestClient;

@Service
public class GeoapifyService {

    // SFU Burnaby Campus search location
    private static final double LATITUDE = 49.277591;
    private static final double LONGITUDE = -122.917204;

    private static final int SEARCH_RADIUS = 5000;
    private static final int API_LIMIT = 50;
    private static final int DISPLAY_LIMIT = 5;

    private static final String CATEGORIES =
            "sport.sports_centre,sport.sports_hall,sport.fitness";

    // Cache duration
    private static final Duration CACHE_DURATION =
            Duration.ofMinutes(5);

    private final String apiKey;
    private final String apiUrl;
    private final RestClient restClient;

    // Shared server-side cache
    private Map<?, ?> cachedResponse;
    private Instant cacheExpiresAt = Instant.EPOCH;

    public GeoapifyService(
            @Value("${geoapify.api.key:}") String apiKey,
            @Value("${geoapify.api.url}") String apiUrl) {

        this.apiKey = apiKey;
        this.apiUrl = apiUrl;

        SimpleClientHttpRequestFactory factory =
                new SimpleClientHttpRequestFactory();

        factory.setConnectTimeout(Duration.ofSeconds(5));
        factory.setReadTimeout(Duration.ofSeconds(5));

        this.restClient = RestClient.builder()
                .requestFactory(factory)
                .build();
    }

    public List<NearbyFacility> findNearbyFacilities(String sport) {

        if (apiKey == null || apiKey.isBlank()) {
            throw new IllegalStateException(
                    "Nearby facility search is not configured.");
        }

        Map<?, ?> response = getPlacesResponse();

        return parseFacilities(response, sport);
    }

    // Reuse cached data until the cache expires
    private synchronized Map<?, ?> getPlacesResponse() {

        if (cachedResponse != null &&
                Instant.now().isBefore(cacheExpiresAt)) {

            System.out.println("Geoapify: Using cached response.");

            return cachedResponse;
        }

        System.out.println("Geoapify: Fetching fresh data.");

        Map<?, ?> response = fetchPlaces();

        // Only cache valid API responses
        if (response == null ||
                !(response.get("features") instanceof List<?>)) {

            throw new IllegalStateException(
                    "Invalid nearby facility response.");
        }

        cachedResponse = response;

        cacheExpiresAt =
                Instant.now().plus(CACHE_DURATION);

        return cachedResponse;
    }

    // Retrieve fresh data from Geoapify
    Map<?, ?> fetchPlaces() {

        try {
            return restClient.get()
                    .uri(apiUrl, builder -> builder
                            .queryParam("categories", CATEGORIES)
                            .queryParam("filter",
                                    "circle:" + LONGITUDE + ","
                                    + LATITUDE + "," + SEARCH_RADIUS)
                            .queryParam("bias",
                                    "proximity:" + LONGITUDE + ","
                                    + LATITUDE)
                            .queryParam("lang", "en")
                            .queryParam("limit", API_LIMIT)
                            .queryParam("apiKey", apiKey)
                            .build())
                    .retrieve()
                    .body(Map.class);

        } catch (RuntimeException ex) {

            System.err.println("Geoapify error type: "
                    + ex.getClass().getName());

            if (ex instanceof org.springframework.web.client.RestClientResponseException responseEx) {
                System.err.println("Geoapify HTTP status: "
                        + responseEx.getStatusCode());
            }

            throw new IllegalStateException(
                    "Unable to retrieve nearby facilities.");
        }
    }

    // Convert Geoapify results into RecQ facility responses
    List<NearbyFacility> parseFacilities(
            Map<?, ?> response, String sport) {

        if (response == null ||
                !(response.get("features") instanceof List<?> features)) {

            throw new IllegalStateException(
                    "Invalid nearby facility response.");
        }

        List<NearbyFacility> facilities = new ArrayList<>();

        for (Object item : features) {

            if (!(item instanceof Map<?, ?> feature) ||
                !(feature.get("properties")
                        instanceof Map<?, ?> properties)) {
                continue;
            }

            String name = readText(properties.get("name"));
            String address = readText(
                    properties.get("formatted"));

            // Skip unnamed facilities
            if (name.isBlank()) {
                continue;
            }

            if (address.isBlank()) {
                address = "Address unavailable";
            }

            // Skip facilities with missing or invalid distance
            if (!(properties.get("distance")
                    instanceof Number distance)) {
                continue;
            }

            double distanceKm = distance.doubleValue() / 1000.0;

            if (!Double.isFinite(distanceKm) ||
                    distanceKm < 0 ||
                    distanceKm > SEARCH_RADIUS / 1000.0) {
                continue;
            }

            boolean sportMatch = matchesSport(properties, sport);

            // Skip facilities explicitly listed for other sports
            String listedSports = getListedSports(properties);

            if (sport != null && !sport.isBlank()
                    && !listedSports.isBlank()
                    && !sportMatch) {
                continue;
            }

            facilities.add(new NearbyFacility(
                    name,
                    address,
                    distanceKm,
                    sportMatch
            ));
        }

        // Prioritize matching sports, then shorter distances
        return facilities.stream()
                .sorted(
                    Comparator
                        .comparing(NearbyFacility::sportMatch)
                        .reversed()
                        .thenComparingDouble(
                                NearbyFacility::distanceKm)
                )
                .limit(DISPLAY_LIMIT)
                .toList();
    }

    private boolean matchesSport(
            Map<?, ?> properties, String sport) {

        if (sport == null || sport.isBlank()) {
            return false;
        }

        String selectedSport =
                sport.trim().toLowerCase(Locale.ROOT);

        String listedSports = getListedSports(properties);

        return Arrays.stream(listedSports.split(";"))
                .map(String::trim)
                .anyMatch(selectedSport::equals);
    }

    private String getListedSports(Map<?, ?> properties) {

        if (properties.get("datasource")
                instanceof Map<?, ?> datasource
                && datasource.get("raw")
                instanceof Map<?, ?> raw) {

            return readText(raw.get("sport"))
                    .toLowerCase(Locale.ROOT);
        }

        return "";
    }

    private String readText(Object value) {
        return value instanceof String text ? text.trim() : "";
    }
}