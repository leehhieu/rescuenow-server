package com.example.rescueserver.company;

import java.util.List;

import com.example.rescueserver.auth.CurrentUser;
import com.example.rescueserver.company.dto.VehicleDto;
import com.example.rescueserver.company.dto.VehicleRequest;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;

import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/company/vehicles")
@Tag(name = "Công ty — xe cứu hộ")
public class CompanyVehicleController {

    private final FleetService fleetService;

    public CompanyVehicleController(FleetService fleetService) {
        this.fleetService = fleetService;
    }

    @GetMapping
    @Operation(summary = "Danh sách xe cứu hộ của công ty (UC-31)")
    public List<VehicleDto> list(@AuthenticationPrincipal Jwt jwt) {
        return fleetService.list(CurrentUser.from(jwt));
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    @Operation(summary = "Thêm xe cứu hộ (UC-31) — trạng thái chỉ AVAILABLE hoặc MAINTENANCE")
    public VehicleDto create(@AuthenticationPrincipal Jwt jwt, @Valid @RequestBody VehicleRequest request) {
        return fleetService.create(CurrentUser.from(jwt), request);
    }

    @PutMapping("/{id}")
    @Operation(summary = "Sửa xe cứu hộ (UC-31) — xe đang làm nhiệm vụ thì không sửa được")
    public VehicleDto update(@AuthenticationPrincipal Jwt jwt, @PathVariable Long id,
                             @Valid @RequestBody VehicleRequest request) {
        return fleetService.update(CurrentUser.from(jwt), id, request);
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @Operation(summary = "Xoá xe cứu hộ (UC-31)")
    public void delete(@AuthenticationPrincipal Jwt jwt, @PathVariable Long id) {
        fleetService.delete(CurrentUser.from(jwt), id);
    }
}
