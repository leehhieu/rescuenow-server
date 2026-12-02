package com.example.rescueserver.location;

public record LocationDto(String id, String name, double lat, double lng) {

    public static LocationDto from(PresetLocation location) {
        return new LocationDto(location.name(), location.displayName(), location.lat(), location.lng());
    }
}
