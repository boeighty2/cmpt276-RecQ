package com.cmpt276g12.RecQ.participant;

import java.util.List;
import java.util.Map;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/facilities")
public class NearbyFacilityController {

    private final GeoapifyService geoapifyService;

    public NearbyFacilityController(
            GeoapifyService geoapifyService) {

        this.geoapifyService = geoapifyService;
    }

    @GetMapping("/nearby")
    public ResponseEntity<?> nearbyFacilities(
            @RequestParam(defaultValue = "") String sport) {

        if (sport.length() > 100) {
            return ResponseEntity.badRequest().body(
                    Map.of("error", "Invalid sport selection."));
        }

        try {
            List<NearbyFacility> facilities =
                    geoapifyService.findNearbyFacilities(sport);

            return ResponseEntity.ok(facilities);

        } catch (IllegalStateException ex) {

            return ResponseEntity
                    .status(HttpStatus.SERVICE_UNAVAILABLE)
                    .body(Map.of(
                            "error",
                            "Nearby facility search is currently unavailable. "
                            + "Please try again later."
                    ));
        }
    }
}