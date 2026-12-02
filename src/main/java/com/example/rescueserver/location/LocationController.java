package com.example.rescueserver.location;

import java.util.Arrays;
import java.util.List;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirements;
import io.swagger.v3.oas.annotations.tags.Tag;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@Tag(name = "Điểm mẫu")
@SecurityRequirements // công khai
public class LocationController {

    private static final List<LocationDto> LOCATIONS =
            Arrays.stream(PresetLocation.values()).map(LocationDto::from).toList();

    @GetMapping("/api/locations")
    @Operation(summary = "Danh sách điểm mẫu dùng làm vị trí giả lập")
    public List<LocationDto> list() {
        return LOCATIONS;
    }
}
