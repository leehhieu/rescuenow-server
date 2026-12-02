package com.example.rescueserver;

import java.time.Clock;

import com.example.rescueserver.auth.TokenService;
import com.example.rescueserver.company.CompanyRepository;
import com.example.rescueserver.company.OfferedServiceRepository;
import com.example.rescueserver.company.RescueVehicleRepository;
import com.example.rescueserver.user.Role;
import com.example.rescueserver.user.User;
import com.example.rescueserver.user.UserRepository;

import org.junit.jupiter.api.BeforeEach;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;

/** Lớp cơ sở cho test tích hợp: toàn bộ context trên H2 (profile {@code test}), CSDL dọn sạch trước mỗi test. */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
public abstract class IntegrationTestBase {

    protected static final String PASSWORD = "secret123";

    @Autowired
    protected MockMvc mvc;
    @Autowired
    protected UserRepository userRepository;
    @Autowired
    protected PasswordEncoder passwordEncoder;
    @Autowired
    protected TokenService tokenService;
    @Autowired
    protected Clock clock;
    @Autowired
    protected CompanyRepository companyRepository;
    @Autowired
    protected OfferedServiceRepository serviceRepository;
    @Autowired
    protected RescueVehicleRepository vehicleRepository;

    /** Xoá theo thứ tự khoá ngoại: bảng con trước, {@code companies} sau cùng (users trỏ tới companies). */
    @BeforeEach
    void cleanDatabase() {
        vehicleRepository.deleteAllInBatch();
        serviceRepository.deleteAllInBatch();
        userRepository.deleteAllInBatch();
        companyRepository.deleteAllInBatch();
    }

    protected User createUser(String phone, Role role) {
        return userRepository.save(new User("Người dùng thử", phone, null,
                passwordEncoder.encode(PASSWORD), role, clock.instant()));
    }

    protected String tokenFor(User user) {
        return tokenService.issue(user).token();
    }

    protected static String bearer(String token) {
        return "Bearer " + token;
    }
}
