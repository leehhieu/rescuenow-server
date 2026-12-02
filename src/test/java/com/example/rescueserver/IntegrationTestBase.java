package com.example.rescueserver;

import java.time.Clock;

import com.example.rescueserver.ai.AiClassificationLogRepository;
import com.example.rescueserver.auth.TokenService;
import com.example.rescueserver.company.Company;
import com.example.rescueserver.company.CompanyRepository;
import com.example.rescueserver.company.CompanyStatus;
import com.example.rescueserver.company.OfferedServiceRepository;
import com.example.rescueserver.company.RescueVehicleRepository;
import com.example.rescueserver.request.RequestStatusHistoryRepository;
import com.example.rescueserver.request.RescueRequestRepository;
import com.example.rescueserver.review.ReviewRepository;
import com.example.rescueserver.user.Role;
import com.example.rescueserver.user.User;
import com.example.rescueserver.user.UserRepository;

import org.junit.jupiter.api.BeforeEach;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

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
    @Autowired
    protected AiClassificationLogRepository aiLogRepository;
    @Autowired
    protected RescueRequestRepository requestRepository;
    @Autowired
    protected RequestStatusHistoryRepository historyRepository;
    @Autowired
    protected ReviewRepository reviewRepository;

    /** Xoá theo thứ tự khoá ngoại: bảng con trước, {@code companies} sau cùng (users trỏ tới companies). */
    @BeforeEach
    void cleanDatabase() {
        reviewRepository.deleteAllInBatch();
        historyRepository.deleteAllInBatch();
        requestRepository.deleteAllInBatch();
        aiLogRepository.deleteAllInBatch();
        vehicleRepository.deleteAllInBatch();
        serviceRepository.deleteAllInBatch();
        userRepository.deleteAllInBatch();
        companyRepository.deleteAllInBatch();
    }

    protected User createUser(String phone, Role role) {
        return userRepository.save(new User("Người dùng thử", phone, null,
                passwordEncoder.encode(PASSWORD), role, clock.instant()));
    }

    /**
     * Tạo công ty ở trạng thái cho trước (đi qua đúng các bước BR-01) kèm tài khoản COMPANY; trả về tài khoản.
     * Mã số DN suy từ SĐT để mỗi công ty trong một test là duy nhất.
     */
    protected User createCompanyAccount(String phone, CompanyStatus status) {
        Company company = new Company("Công ty " + phone, "01" + phone.substring(2), "1 Đường Thử, Hà Nội",
                "0981000000", 21.0050, 105.8430, 10, clock.instant());
        switch (status) {
            case PENDING -> { }
            case APPROVED -> company.approve();
            case REJECTED -> company.reject("Hồ sơ không hợp lệ");
            case SUSPENDED -> {
                company.approve();
                company.suspend("Tạm khoá để kiểm tra");
            }
        }
        companyRepository.save(company);
        return userRepository.save(User.companyAccount("Quản lý " + phone, phone, null,
                passwordEncoder.encode(PASSWORD), company, clock.instant()));
    }

    /** Gửi request có token (nếu khác null) và thân JSON (nếu khác null). */
    protected ResultActions call(MockHttpServletRequestBuilder request, String token, String json) throws Exception {
        if (token != null) {
            request.header("Authorization", bearer(token));
        }
        if (json != null) {
            request.contentType(MediaType.APPLICATION_JSON).content(json);
        }
        return mvc.perform(request);
    }

    protected String tokenFor(User user) {
        return tokenService.issue(user).token();
    }

    protected static String bearer(String token) {
        return "Bearer " + token;
    }
}
