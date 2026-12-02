package com.example.rescueserver.company;

import java.util.List;

import com.example.rescueserver.auth.CurrentUser;
import com.example.rescueserver.company.dto.OfferedServiceDto;
import com.example.rescueserver.company.dto.OfferedServiceRequest;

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
@RequestMapping("/api/company/services")
@Tag(name = "Công ty — dịch vụ & bảng giá")
public class CompanyServiceController {

    private final PriceListService priceListService;

    public CompanyServiceController(PriceListService priceListService) {
        this.priceListService = priceListService;
    }

    @GetMapping
    @Operation(summary = "Bảng giá dịch vụ của công ty (UC-30)")
    public List<OfferedServiceDto> list(@AuthenticationPrincipal Jwt jwt) {
        return priceListService.list(CurrentUser.from(jwt));
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    @Operation(summary = "Thêm dịch vụ cho một loại xe (UC-30)")
    public OfferedServiceDto create(@AuthenticationPrincipal Jwt jwt,
                                    @Valid @RequestBody OfferedServiceRequest request) {
        return priceListService.create(CurrentUser.from(jwt), request);
    }

    @PutMapping("/{id}")
    @Operation(summary = "Sửa giá / bật tắt dịch vụ (UC-30)")
    public OfferedServiceDto update(@AuthenticationPrincipal Jwt jwt, @PathVariable Long id,
                                    @Valid @RequestBody OfferedServiceRequest request) {
        return priceListService.update(CurrentUser.from(jwt), id, request);
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @Operation(summary = "Xoá dịch vụ (UC-30)")
    public void delete(@AuthenticationPrincipal Jwt jwt, @PathVariable Long id) {
        priceListService.delete(CurrentUser.from(jwt), id);
    }
}
