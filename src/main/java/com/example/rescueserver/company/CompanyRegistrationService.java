package com.example.rescueserver.company;

import java.time.Clock;
import java.util.Map;

import com.example.rescueserver.auth.AuthService;
import com.example.rescueserver.common.error.ApiException;
import com.example.rescueserver.common.error.ErrorCode;
import com.example.rescueserver.company.dto.CompanyInfoRequest;
import com.example.rescueserver.company.dto.CompanyRegistrationRequest;
import com.example.rescueserver.company.dto.CompanyRegistrationResponse;
import com.example.rescueserver.user.User;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** UC-01 (COMPANY), BR-02: tạo tài khoản + công ty {@code PENDING} trong một transaction, chờ admin duyệt. */
@Service
public class CompanyRegistrationService {

    private final AuthService authService;
    private final CompanyRepository companyRepository;
    private final Clock clock;

    public CompanyRegistrationService(AuthService authService, CompanyRepository companyRepository, Clock clock) {
        this.authService = authService;
        this.companyRepository = companyRepository;
        this.clock = clock;
    }

    @Transactional
    public CompanyRegistrationResponse register(CompanyRegistrationRequest request) {
        CompanyInfoRequest info = request.company();
        // Kiểm trùng hết trước khi ghi để không tạo công ty "mồ côi" rồi mới phát hiện trùng SĐT
        authService.ensureAccountAvailable(request.account(), AuthService.COMPANY_ACCOUNT_PREFIX);
        if (companyRepository.existsByLicenseNo(info.licenseNo())) {
            String message = "Mã số doanh nghiệp đã được đăng ký";
            throw new ApiException(ErrorCode.DUPLICATE, message, Map.of("company.licenseNo", message));
        }
        Company company = companyRepository.save(new Company(info.name(), info.licenseNo(), info.address(),
                info.phone(), info.lat(), info.lng(), info.serviceRadiusKm(), clock.instant()));
        User account = authService.createAccount(request.account(), company);
        return new CompanyRegistrationResponse(account.getId(), company.getId(), company.getStatus());
    }
}
