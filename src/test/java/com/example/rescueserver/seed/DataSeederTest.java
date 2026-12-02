package com.example.rescueserver.seed;

import static org.assertj.core.api.Assertions.assertThat;

import java.math.BigDecimal;

import com.example.rescueserver.IntegrationTestBase;
import com.example.rescueserver.company.CompanyStatus;
import com.example.rescueserver.user.Role;
import com.example.rescueserver.user.User;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

class DataSeederTest extends IntegrationTestBase {

    @Autowired
    private DataSeeder seeder;

    @Test
    void seedOnEmptyDatabase_createsAccountsAndEightCompanies() {
        seeder.seedIfEmpty();

        assertThat(userRepository.findAll()).filteredOn(u -> u.getRole() == Role.ADMIN).hasSize(1);
        assertThat(userRepository.findAll()).filteredOn(u -> u.getRole() == Role.USER).hasSize(5);
        assertThat(userRepository.findAll()).filteredOn(u -> u.getRole() == Role.COMPANY).hasSize(8);
        User admin = userRepository.findByPhone("0900000001").orElseThrow();
        assertThat(passwordEncoder.matches(DataSeeder.DEMO_PASSWORD, admin.getPasswordHash())).isTrue();

        assertThat(companyRepository.count()).isEqualTo(8);
        assertThat(companyRepository.findByStatusOrderByCreatedAtDesc(CompanyStatus.APPROVED)).hasSize(6);
        assertThat(companyRepository.findByStatusOrderByCreatedAtDesc(CompanyStatus.PENDING))
                .singleElement().satisfies(c -> assertThat(c.getName()).isEqualTo("Cứu hộ Tây Hồ"));
        assertThat(companyRepository.findByStatusOrderByCreatedAtDesc(CompanyStatus.SUSPENDED))
                .singleElement().satisfies(c -> assertThat(c.getStatusNote()).isNotBlank());
        assertThat(vehicleRepository.count()).isEqualTo(14);
    }

    @Test
    void seedTwice_doesNotDuplicate() {
        seeder.seedIfEmpty();
        seeder.seedIfEmpty();

        assertThat(userRepository.count()).isEqualTo(14);
        assertThat(companyRepository.count()).isEqualTo(8);
    }

    @Test
    void existingUsers_skipAccountsButStillSeedCompanies() {
        // Mô phỏng CSDL đã có dữ liệu của phase trước: chỉ có tài khoản, chưa có công ty
        createUser("0987654321", Role.USER);

        seeder.seedIfEmpty();

        assertThat(userRepository.findByPhone("0900000001")).isEmpty();
        assertThat(companyRepository.count()).isEqualTo(8);
        assertThat(userRepository.count()).isEqualTo(1 + 8);
    }

    @Test
    void priceFactor_roundsHalfUpToThousand() {
        assertThat(DataSeeder.applyFactor(50_000, new BigDecimal("1.1"))).isEqualTo(55_000);
        assertThat(DataSeeder.applyFactor(5_000, new BigDecimal("0.9"))).isEqualTo(5_000); // 4 500 → 5 000
        assertThat(DataSeeder.applyFactor(150_000, new BigDecimal("1.2"))).isEqualTo(180_000);
        assertThat(DataSeeder.applyFactor(8_000, new BigDecimal("1.1"))).isEqualTo(9_000); // 8 800 → 9 000
    }
}
