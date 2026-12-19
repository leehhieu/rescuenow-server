package com.example.rescueserver.matching;

import java.util.List;

import com.example.rescueserver.matching.dto.CompanyPublicDto;
import com.example.rescueserver.matching.dto.LocationParams;
import com.example.rescueserver.matching.dto.MatchDto;
import com.example.rescueserver.matching.dto.MatchRequest;
import com.example.rescueserver.matching.dto.NearbyCompanyDto;
import com.example.rescueserver.matching.dto.NearbyParams;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

@RestController
@Tag(name = "Người dùng — tìm đơn vị cứu hộ")
public class MatchingController {

    private final MatchingService matchingService;
    private final CompanyDirectoryService directoryService;

    public MatchingController(MatchingService matchingService, CompanyDirectoryService directoryService) {
        this.matchingService = matchingService;
        this.directoryService = directoryService;
    }

    @PostMapping("/api/matching/search")
    @Operation(summary = "Gợi ý tối đa 5 công ty phù hợp (UC-12, BR-03) kèm khoảng cách, ETA, giá dự kiến (BR-11), "
            + "điểm và lý do xếp hạng; rỗng nếu không có công ty nào phù hợp")
    public List<MatchDto> search(@Valid @RequestBody MatchRequest request) {
        return matchingService.search(request.toQuery());
    }

    @GetMapping("/api/matching/nearby")
    @Operation(summary = "Danh sách đội cứu hộ đã duyệt quanh vị trí (UC-18): công ty chọn được trước, rồi gần trước; "
            + "công ty ngoài bán kính / hết xe vẫn hiện ở cuối kèm cờ inRange, hasAvailableVehicle")
    public List<NearbyCompanyDto> nearby(@Valid @ModelAttribute NearbyParams params) {
        return directoryService.nearby(params);
    }

    @GetMapping("/api/matching/companies/{id}")
    @Operation(summary = "Hồ sơ công khai của công ty đã duyệt (UC-18): bảng giá đang bật kèm giá dự kiến (BR-11), "
            + "5 đánh giá hiển thị gần nhất; công ty chưa duyệt / không tồn tại → 404")
    public CompanyPublicDto company(@PathVariable Long id, @Valid @ModelAttribute LocationParams location) {
        return directoryService.profile(id, location.lat(), location.lng());
    }
}
