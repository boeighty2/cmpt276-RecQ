package com.cmpt276g12.RecQ.participant;

/**
 * Represents a nearby alternative sports facility
 * returned by the Geoapify Places API.
 */
public record NearbyFacility(
    String name,
    String address,
    double distanceKm,
    boolean sportMatch
) {
}