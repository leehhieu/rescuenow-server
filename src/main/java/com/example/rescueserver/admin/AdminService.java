package com.example.rescueserver.admin;

import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.function.Consumer;
import java.util.function.Function;
import java.util.stream.Collectors;

import com.example.rescueserver.admin.dto.AdminCompanyDto;
import com.example.rescueserver.admin.dto.AdminUserDto;
import com.example.rescueserver.common.error.ApiException;
import com.example.rescueserver.common.error.ErrorCode;
import com.example.rescueserver.company.Company;
import com.example.rescueserver.company.CompanyRepository;
import com.example.rescueserver.company.CompanyStatus;
import com.example.rescueserver.user.Role;
import com.example.rescueserver.user.User;
import com.example.rescueserver.user.UserRepository;

import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * UC-40: duyệt / từ chối / tạm khoá / mở lại công ty (BR-01 — luật chuyển trạng thái nằm trong {@link Company}).
 * UC-41: tìm, khoá / mở tài khoản. Tạm khoá công ty không huỷ yêu cầu đang làm (công ty vẫn hoàn tất được).
 */
@Service
public class AdminService {

    static final int USER_SEARCH_LIMIT = 100;

    private final CompanyRepository companyRepository;
    private final UserRepository userRepository;

    public AdminService(CompanyRepository companyRepository, UserRepository userRepository) {
        this.companyRepository = companyRepository;
        this.userRepository = userRepository;
    }

    // ---- Công ty ----

    @Transactional(readOnly = true)
    public List<AdminCompanyDto> listCompanies(CompanyStatus status) {
        List<Company> companies = status == null
                ? companyRepository.findAllByOrderByCreatedAtDesc()
                : companyRepository.findByStatusOrderByCreatedAtDesc(status);
        Map<Long, User> accounts = companies.isEmpty() ? Map.of()
                : userRepository.findCompanyAccounts(companies.stream().map(Company::getId).toList()).stream()
                        .collect(Collectors.toMap(u -> u.getCompany().getId(), Function.identity()));
        return companies.stream().map(c -> AdminCompanyDto.from(c, accounts.get(c.getId()))).toList();
    }

    @Transactional
    public AdminCompanyDto approve(Long companyId) {
        return changeCompany(companyId, Company::approve);
    }

    @Transactional
    public AdminCompanyDto reject(Long companyId, String note) {
        return changeCompany(companyId, c -> c.reject(note));
    }

    @Transactional
    public AdminCompanyDto suspend(Long companyId, String note) {
        return changeCompany(companyId, c -> c.suspend(note));
    }

    @Transactional
    public AdminCompanyDto reactivate(Long companyId) {
        return changeCompany(companyId, Company::reactivate);
    }

    private AdminCompanyDto changeCompany(Long companyId, Consumer<Company> transition) {
        Company company = companyRepository.findById(companyId)
                .orElseThrow(() -> new ApiException(ErrorCode.NOT_FOUND, "Không tìm thấy công ty"));
        transition.accept(company);
        User account = userRepository.findCompanyAccounts(List.of(companyId)).stream().findFirst().orElse(null);
        return AdminCompanyDto.from(company, account);
    }

    // ---- Tài khoản ----

    @Transactional(readOnly = true)
    public List<AdminUserDto> searchUsers(Role role, String q) {
        String keyword = q == null || q.isBlank() ? null : q.trim().toLowerCase(Locale.ROOT);
        String pattern = keyword == null ? null : "%" + escapeLike(keyword) + "%";
        return userRepository.search(role, pattern, PageRequest.of(0, USER_SEARCH_LIMIT)).stream()
                .map(AdminUserDto::from).toList();
    }

    @Transactional
    public AdminUserDto lock(Long userId) {
        User user = findUser(userId);
        if (user.getRole() == Role.ADMIN) {
            throw new ApiException(ErrorCode.FORBIDDEN, "Không thể khoá tài khoản quản trị");
        }
        user.lock();
        return AdminUserDto.from(user);
    }

    @Transactional
    public AdminUserDto unlock(Long userId) {
        User user = findUser(userId);
        user.unlock();
        return AdminUserDto.from(user);
    }

    private User findUser(Long userId) {
        return userRepository.findById(userId)
                .orElseThrow(() -> new ApiException(ErrorCode.NOT_FOUND, "Không tìm thấy tài khoản"));
    }

    /** Người dùng gõ "%" hay "_" thì tìm đúng ký tự đó, không thành ký tự đại diện của LIKE. */
    private static String escapeLike(String value) {
        return value.replace("\\", "\\\\").replace("%", "\\%").replace("_", "\\_");
    }
}
