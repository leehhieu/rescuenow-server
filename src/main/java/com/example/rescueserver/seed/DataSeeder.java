package com.example.rescueserver.seed;

import java.time.Clock;
import java.time.Instant;
import java.util.List;

import com.example.rescueserver.user.Role;
import com.example.rescueserver.user.User;
import com.example.rescueserver.user.UserRepository;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

/**
 * Dữ liệu mẫu cho demo (Plan/01-du-lieu.md mục 5). Chỉ chạy khi {@code app.seed.enabled=true} và bảng
 * {@code users} đang trống, nên khởi động lại server không tạo trùng. Các phase sau thêm {@code seedCompanies()}
 * (P3), {@code seedHistory()} (P5), chạy theo thứ tự trong {@link #seedIfEmpty()}.
 */
@Component
public class DataSeeder implements ApplicationRunner {

    /** Mật khẩu chung của mọi tài khoản demo — chỉ dùng chạy local (Plan/01-du-lieu.md mục 5). */
    static final String DEMO_PASSWORD = "Demo@123";

    private static final Logger log = LoggerFactory.getLogger(DataSeeder.class);

    private record Account(String phone, String fullName, Role role) {
    }

    private static final List<Account> ACCOUNTS = List.of(
            new Account("0900000001", "Quản trị viên", Role.ADMIN),
            new Account("0911111111", "Nguyễn Văn An", Role.USER),
            new Account("0911111112", "Trần Thị Bình", Role.USER),
            new Account("0911111113", "Lê Minh Châu", Role.USER),
            new Account("0911111114", "Phạm Quốc Dũng", Role.USER),
            new Account("0911111115", "Hoàng Thu Hà", Role.USER));

    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;
    private final Clock clock;
    private final boolean enabled;

    public DataSeeder(UserRepository userRepository, PasswordEncoder passwordEncoder, Clock clock,
                      @Value("${app.seed.enabled:false}") boolean enabled) {
        this.userRepository = userRepository;
        this.passwordEncoder = passwordEncoder;
        this.clock = clock;
        this.enabled = enabled;
    }

    @Override
    public void run(ApplicationArguments args) {
        if (enabled) {
            seedIfEmpty();
        }
    }

    @Transactional
    public void seedIfEmpty() {
        if (userRepository.count() > 0) {
            log.info("Bỏ qua seed: CSDL đã có dữ liệu");
            return;
        }
        seedAccounts();
        log.info("Đã seed {} tài khoản demo", ACCOUNTS.size());
    }

    private void seedAccounts() {
        // Băm một lần rồi dùng chung: BCrypt chậm có chủ đích, băm 6 lần làm khởi động chậm vô ích
        String hash = passwordEncoder.encode(DEMO_PASSWORD);
        Instant now = clock.instant();
        for (Account account : ACCOUNTS) {
            userRepository.save(new User(account.fullName(), account.phone(), null, hash, account.role(), now));
        }
    }
}
