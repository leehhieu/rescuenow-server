package com.example.rescueserver.seed;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

import com.example.rescueserver.IntegrationTestBase;
import com.example.rescueserver.common.domain.ServiceCode;
import com.example.rescueserver.common.domain.VehicleType;
import com.example.rescueserver.common.util.GeoUtils;
import com.example.rescueserver.company.Company;
import com.example.rescueserver.company.CompanyStatus;
import com.example.rescueserver.company.RescueVehicleStatus;
import com.example.rescueserver.location.PresetLocation;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.springframework.beans.factory.annotation.Autowired;

/**
 * Bảo vệ kịch bản demo (Plan/01-du-lieu.md mục 5.3): mỗi điểm mẫu trừ NOI_BAI có ≥ 2 công ty APPROVED có xe
 * AVAILABLE phục vụ trong bán kính; NOI_BAI không có công ty nào. Sửa seed làm hỏng điều này thì test fail.
 */
class SeedCoverageTest extends IntegrationTestBase {

    @Autowired
    private DataSeeder seeder;

    @BeforeEach
    void seed() {
        seeder.seedIfEmpty();
    }

    /** Công ty APPROVED, có xe AVAILABLE, vị trí nằm trong bán kính — đúng điều kiện vị trí + xe của BR-03. */
    private List<Company> servingCompanies(PresetLocation location) {
        return companyRepository.findByStatusOrderByCreatedAtDesc(CompanyStatus.APPROVED).stream()
                .filter(c -> vehicleRepository.existsByCompanyIdAndStatus(c.getId(), RescueVehicleStatus.AVAILABLE))
                .filter(c -> GeoUtils.distanceKm(c.getLat(), c.getLng(), location.lat(), location.lng())
                        <= c.getServiceRadiusKm())
                .toList();
    }

    private Set<String> servingNames(PresetLocation location, ServiceCode code, VehicleType type) {
        return servingCompanies(location).stream()
                .filter(c -> serviceRepository.existsByCompanyIdAndServiceCodeAndVehicleType(c.getId(), code, type))
                .map(Company::getName)
                .collect(Collectors.toSet());
    }

    @ParameterizedTest
    @EnumSource(value = PresetLocation.class, names = "NOI_BAI", mode = EnumSource.Mode.EXCLUDE)
    void everyLocationExceptNoiBai_hasAtLeastTwoServingCompanies(PresetLocation location) {
        assertThat(servingCompanies(location)).as(location.name()).hasSizeGreaterThanOrEqualTo(2);
    }

    @Test
    void noiBai_hasNoServingCompany() {
        assertThat(servingCompanies(PresetLocation.NOI_BAI)).isEmpty();
    }

    @Test
    void documentedExamples() {
        assertThat(servingNames(PresetLocation.BACH_KHOA, ServiceCode.TIRE_REPAIR, VehicleType.MOTORBIKE))
                .containsExactlyInAnyOrder("Cứu hộ Hoàn Kiếm 24/7", "Cứu hộ Thanh Xuân", "Sửa xe lưu động Long Biên",
                        "Cứu hộ Đống Đa 365", "Cứu hộ Hai Bà Trưng 24h");
        assertThat(servingNames(PresetLocation.CAU_GIAY, ServiceCode.TOWING, VehicleType.CAR))
                .containsExactlyInAnyOrder("Cứu hộ Cầu Giấy", "Cứu hộ Thanh Xuân", "Cứu hộ Hà Đông");
    }

    @Test
    void myDinhCompanyHasNoAvailableVehicle_soItIsHidden() {
        assertThat(servingCompanies(PresetLocation.MY_DINH)).extracting(Company::getName)
                .doesNotContain("Cứu hộ Mỹ Đình");
    }

    @Test
    void haversine_knownDistance() {
        // Hồ Hoàn Kiếm → ĐH Bách khoa ≈ 2,8 km đường chim bay
        double km = GeoUtils.distanceKm(PresetLocation.HOAN_KIEM.lat(), PresetLocation.HOAN_KIEM.lng(),
                PresetLocation.BACH_KHOA.lat(), PresetLocation.BACH_KHOA.lng());
        assertThat(km).isBetween(2.5, 3.1);
        assertThat(GeoUtils.distanceKm(21.0, 105.8, 21.0, 105.8)).isZero();
    }
}
