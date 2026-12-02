package com.example.rescueserver.auth;

import java.time.Clock;

import com.example.rescueserver.auth.dto.LoginRequest;
import com.example.rescueserver.auth.dto.LoginResponse;
import com.example.rescueserver.auth.dto.RegisterRequest;
import com.example.rescueserver.common.error.ApiException;
import com.example.rescueserver.common.error.ErrorCode;
import com.example.rescueserver.company.Company;
import com.example.rescueserver.user.Role;
import com.example.rescueserver.user.User;
import com.example.rescueserver.user.UserDto;
import com.example.rescueserver.user.UserRepository;

import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Đăng ký tài khoản USER (UC-01) và đăng nhập (UC-02). */
@Service
public class AuthService {

    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;
    private final TokenService tokenService;
    private final Clock clock;
    /** Hash giả để thời gian xử lý "không có SĐT" và "sai mật khẩu" như nhau (không lộ SĐT nào đã đăng ký). */
    private final String dummyHash;

    public AuthService(UserRepository userRepository, PasswordEncoder passwordEncoder,
                       TokenService tokenService, Clock clock) {
        this.userRepository = userRepository;
        this.passwordEncoder = passwordEncoder;
        this.tokenService = tokenService;
        this.clock = clock;
        this.dummyHash = passwordEncoder.encode("dummy-password-for-timing");
    }

    @Transactional
    public UserDto register(RegisterRequest request) {
        return UserDto.from(createAccount(request, null));
    }

    /**
     * Kiểm trùng SĐT/email, băm mật khẩu rồi lưu tài khoản: {@code company == null} → USER, ngược lại → tài khoản
     * COMPANY của công ty đó. Dùng chung cho đăng ký người dùng và đăng ký công ty (chạy trong transaction của nơi gọi).
     */
    @Transactional
    public User createAccount(RegisterRequest request, Company company) {
        ensureAccountAvailable(request);
        String hash = passwordEncoder.encode(request.password());
        User user = company == null
                ? new User(request.fullName(), request.phone(), request.email(), hash, Role.USER, clock.instant())
                : User.companyAccount(request.fullName(), request.phone(), request.email(), hash, company,
                        clock.instant());
        return userRepository.save(user);
    }

    /** Ném 409 {@code DUPLICATE} nếu SĐT hoặc email đã có người dùng. */
    public void ensureAccountAvailable(RegisterRequest request) {
        if (userRepository.existsByPhone(request.phone())) {
            throw new ApiException(ErrorCode.DUPLICATE, "Số điện thoại đã được đăng ký");
        }
        if (request.email() != null && userRepository.existsByEmail(request.email())) {
            throw new ApiException(ErrorCode.DUPLICATE, "Email đã được đăng ký");
        }
    }

    @Transactional(readOnly = true)
    public LoginResponse login(LoginRequest request) {
        User user = userRepository.findByPhone(request.phone()).orElse(null);
        String hash = user != null ? user.getPasswordHash() : dummyHash;
        boolean passwordMatches = passwordEncoder.matches(request.password(), hash);
        if (user == null || !passwordMatches) {
            throw new ApiException(ErrorCode.BAD_CREDENTIALS);
        }
        // Chỉ báo "bị khoá" khi đã đúng mật khẩu, để người ngoài không dò được trạng thái tài khoản
        if (user.isLocked()) {
            throw new ApiException(ErrorCode.ACCOUNT_LOCKED);
        }
        TokenService.IssuedToken issued = tokenService.issue(user);
        return new LoginResponse(issued.token(), issued.expiresAt(), UserDto.from(user));
    }
}
