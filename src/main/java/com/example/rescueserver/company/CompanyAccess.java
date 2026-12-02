package com.example.rescueserver.company;

import java.util.Set;

import com.example.rescueserver.auth.CurrentUser;
import com.example.rescueserver.common.error.ApiException;
import com.example.rescueserver.common.error.ErrorCode;

import org.springframework.stereotype.Component;

/**
 * Dùng chung cho mọi endpoint {@code /api/company/**}: lấy công ty của tài khoản đang đăng nhập và kiểm trạng thái
 * công ty theo bảng ở Plan/02-api.md mục 4 (P5 dùng {@link #requireStatus} cho nhóm endpoint yêu cầu cứu hộ).
 */
@Component
public class CompanyAccess {

    private final CompanyRepository companyRepository;

    public CompanyAccess(CompanyRepository companyRepository) {
        this.companyRepository = companyRepository;
    }

    /** Công ty của người gọi; tài khoản không gắn công ty → 403 (phòng thủ, SecurityConfig đã chặn theo vai trò). */
    public Company currentCompany(CurrentUser user) {
        if (user.companyId() == null) {
            throw new ApiException(ErrorCode.FORBIDDEN);
        }
        return companyRepository.findById(user.companyId())
                .orElseThrow(() -> new ApiException(ErrorCode.NOT_FOUND, "Không tìm thấy công ty"));
    }

    public Company currentCompany(CurrentUser user, Set<CompanyStatus> allowed) {
        Company company = currentCompany(user);
        requireStatus(company, allowed);
        return company;
    }

    public void requireStatus(Company company, Set<CompanyStatus> allowed) {
        if (!allowed.contains(company.getStatus())) {
            throw new ApiException(ErrorCode.COMPANY_NOT_APPROVED);
        }
    }
}
