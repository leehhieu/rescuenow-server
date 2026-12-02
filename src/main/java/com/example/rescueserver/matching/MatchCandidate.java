package com.example.rescueserver.matching;

import com.example.rescueserver.company.Company;
import com.example.rescueserver.company.OfferedService;

/**
 * Dữ liệu một công ty cần để xét BR-03, đã nạp sẵn từ CSDL — nhờ vậy {@link MatchingStrategy} là logic thuần, test
 * được không cần Spring.
 *
 * @param service              dòng bảng giá của công ty cho đúng (dịch vụ, loại xe); {@code null} nếu không có
 * @param hasAvailableVehicle  công ty có ≥ 1 xe {@code AVAILABLE}
 */
public record MatchCandidate(Company company, OfferedService service, boolean hasAvailableVehicle) {
}
