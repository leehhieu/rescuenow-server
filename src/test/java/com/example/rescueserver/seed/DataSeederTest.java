package com.example.rescueserver.seed;

import static org.assertj.core.api.Assertions.assertThat;

import com.example.rescueserver.IntegrationTestBase;
import com.example.rescueserver.user.Role;
import com.example.rescueserver.user.User;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

class DataSeederTest extends IntegrationTestBase {

    @Autowired
    private DataSeeder seeder;

    @Test
    void seedOnEmptyDatabase_createsAdminAndFiveUsers() {
        seeder.seedIfEmpty();

        assertThat(userRepository.count()).isEqualTo(6);
        User admin = userRepository.findByPhone("0900000001").orElseThrow();
        assertThat(admin.getRole()).isEqualTo(Role.ADMIN);
        assertThat(passwordEncoder.matches(DataSeeder.DEMO_PASSWORD, admin.getPasswordHash())).isTrue();
        assertThat(userRepository.findAll()).filteredOn(u -> u.getRole() == Role.USER).hasSize(5);
    }

    @Test
    void seedTwice_doesNotDuplicate() {
        seeder.seedIfEmpty();
        seeder.seedIfEmpty();

        assertThat(userRepository.count()).isEqualTo(6);
    }

    @Test
    void seedSkipsWhenDatabaseAlreadyHasUsers() {
        createUser("0987654321", Role.USER);

        seeder.seedIfEmpty();

        assertThat(userRepository.count()).isEqualTo(1);
    }
}
