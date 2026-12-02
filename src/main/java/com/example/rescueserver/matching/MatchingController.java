package com.example.rescueserver.matching;

import java.util.List;

import com.example.rescueserver.matching.dto.MatchDto;
import com.example.rescueserver.matching.dto.MatchRequest;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;

import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

@RestController
@Tag(name = "Người dùng — tìm đơn vị cứu hộ")
public class MatchingController {

    private final MatchingService matchingService;

    public MatchingController(MatchingService matchingService) {
        this.matchingService = matchingService;
    }

    @PostMapping("/api/matching/search")
    @Operation(summary = "Gợi ý tối đa 5 công ty phù hợp (UC-12, BR-03) kèm khoảng cách, ETA, giá dự kiến (BR-11), "
            + "điểm và lý do xếp hạng; rỗng nếu không có công ty nào phù hợp")
    public List<MatchDto> search(@Valid @RequestBody MatchRequest request) {
        return matchingService.search(request.toQuery());
    }
}
