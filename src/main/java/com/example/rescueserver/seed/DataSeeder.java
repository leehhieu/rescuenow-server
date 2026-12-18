package com.example.rescueserver.seed;

import static com.example.rescueserver.common.domain.ServiceCode.BATTERY_REPLACE;
import static com.example.rescueserver.common.domain.ServiceCode.FUEL_DELIVERY;
import static com.example.rescueserver.common.domain.ServiceCode.JUMP_START;
import static com.example.rescueserver.common.domain.ServiceCode.LOCKOUT_SERVICE;
import static com.example.rescueserver.common.domain.ServiceCode.ONSITE_REPAIR;
import static com.example.rescueserver.common.domain.ServiceCode.TIRE_REPAIR;
import static com.example.rescueserver.common.domain.ServiceCode.TIRE_REPLACE;
import static com.example.rescueserver.common.domain.ServiceCode.TOWING;
import static com.example.rescueserver.common.domain.VehicleType.CAR;
import static com.example.rescueserver.common.domain.VehicleType.MOTORBIKE;
import static com.example.rescueserver.company.RescueVehicleKind.SERVICE_VAN;
import static com.example.rescueserver.company.RescueVehicleKind.TOW_TRUCK;
import static com.example.rescueserver.company.RescueVehicleStatus.AVAILABLE;
import static com.example.rescueserver.company.RescueVehicleStatus.MAINTENANCE;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;

import com.example.rescueserver.common.domain.ServiceCode;
import com.example.rescueserver.common.domain.VehicleType;
import com.example.rescueserver.company.Company;
import com.example.rescueserver.company.CompanyRepository;
import com.example.rescueserver.company.CompanyStatus;
import com.example.rescueserver.company.OfferedService;
import com.example.rescueserver.company.OfferedServiceRepository;
import com.example.rescueserver.company.RescueVehicle;
import com.example.rescueserver.company.RescueVehicleKind;
import com.example.rescueserver.company.RescueVehicleRepository;
import com.example.rescueserver.company.RescueVehicleStatus;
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
 * Dữ liệu mẫu cho demo (Plan/01-du-lieu.md mục 5). Chỉ chạy khi {@code app.seed.enabled=true}. Mỗi bước chỉ chạy
 * khi bảng của nó còn trống — tài khoản khi {@code users} trống, công ty khi {@code companies} trống — nên khởi động
 * lại không tạo trùng, và CSDL đã có dữ liệu của phase trước vẫn nhận được phần seed mới mà không phải xoá CSDL.
 * Lịch sử yêu cầu + đánh giá (P5) ở {@link HistorySeeder}, theo cùng cách (chỉ khi {@code rescue_requests} trống).
 */
@Component
public class DataSeeder implements ApplicationRunner {

    /** Mật khẩu chung của mọi tài khoản demo — chỉ dùng chạy local (Plan/01-du-lieu.md mục 5). */
    static final String DEMO_PASSWORD = "Demo@123";

    private static final Logger log = LoggerFactory.getLogger(DataSeeder.class);

    // ---- Tài khoản: 1 admin + 1 người dùng (mục 5.1); tài khoản công ty tạo cùng công ty ----

    private record Account(String phone, String fullName, Role role) {
    }

    private static final List<Account> ACCOUNTS = List.of(
            new Account("0900000001", "Quản trị viên", Role.ADMIN),
            new Account("0911111111", "Nguyễn Văn An", Role.USER));

    // ---- Bảng giá gốc VND (mục 5.4): xe máy cơ bản, /km; ô tô cơ bản, /km ----

    private record BasePrice(long motoBase, long motoPerKm, long carBase, long carPerKm) {
        long base(VehicleType type) {
            return type == MOTORBIKE ? motoBase : carBase;
        }

        long perKm(VehicleType type) {
            return type == MOTORBIKE ? motoPerKm : carPerKm;
        }
    }

    private static final Map<ServiceCode, BasePrice> BASE_PRICES = new EnumMap<>(Map.of(
            TIRE_REPAIR, new BasePrice(50_000, 5_000, 150_000, 10_000),
            TIRE_REPLACE, new BasePrice(120_000, 5_000, 300_000, 10_000),
            JUMP_START, new BasePrice(80_000, 5_000, 200_000, 10_000),
            BATTERY_REPLACE, new BasePrice(100_000, 5_000, 300_000, 10_000),
            FUEL_DELIVERY, new BasePrice(60_000, 5_000, 120_000, 8_000),
            ONSITE_REPAIR, new BasePrice(100_000, 5_000, 300_000, 15_000),
            TOWING, new BasePrice(150_000, 10_000, 500_000, 25_000),
            LOCKOUT_SERVICE, new BasePrice(150_000, 5_000, 300_000, 10_000)));

    // ---- Công ty C1–C10 (mục 5.3) ----

    private record Offer(ServiceCode code, VehicleType type) {
    }

    private record Vehicle(String plateNo, RescueVehicleKind kind, RescueVehicleStatus status) {
    }

    private record SeedCompany(String name, String address, String hotline, double lat, double lng,
                               double radiusKm, CompanyStatus status, String statusNote, String priceFactor,
                               List<Offer> offers, List<Vehicle> vehicles) {
    }

    private static List<Offer> both(ServiceCode... codes) {
        List<Offer> offers = new ArrayList<>();
        for (ServiceCode code : codes) {
            offers.add(new Offer(code, MOTORBIKE));
            offers.add(new Offer(code, CAR));
        }
        return offers;
    }

    private static List<Offer> only(VehicleType type, ServiceCode... codes) {
        List<Offer> offers = new ArrayList<>();
        for (ServiceCode code : codes) {
            offers.add(new Offer(code, type));
        }
        return offers;
    }

    private static List<Offer> concat(List<Offer> a, List<Offer> b) {
        List<Offer> all = new ArrayList<>(a);
        all.addAll(b);
        return all;
    }

    /** C2 và C6 dùng chung danh mục: ô tô đủ loại, xe máy chỉ kéo xe. */
    private static final List<Offer> CAR_FOCUSED = concat(
            only(CAR, TOWING, TIRE_REPLACE, BATTERY_REPLACE, JUMP_START, LOCKOUT_SERVICE),
            only(MOTORBIKE, TOWING));

    private static final List<SeedCompany> COMPANIES = List.of(
            new SeedCompany("Cứu hộ Hoàn Kiếm 24/7", "15 Hàng Bài, Q. Hoàn Kiếm, Hà Nội", "02439000001",
                    21.0310, 105.8490, 10, CompanyStatus.APPROVED, null, "1.1",
                    both(TIRE_REPAIR, JUMP_START, FUEL_DELIVERY, ONSITE_REPAIR),
                    List.of(new Vehicle("29C-111.11", SERVICE_VAN, AVAILABLE),
                            new Vehicle("29X1-111.12", RescueVehicleKind.MOTORBIKE, AVAILABLE))),
            new SeedCompany("Cứu hộ Cầu Giấy", "120 Trần Duy Hưng, Q. Cầu Giấy, Hà Nội", "0981000002",
                    21.0330, 105.7900, 12, CompanyStatus.APPROVED, null, "1.0", CAR_FOCUSED,
                    List.of(new Vehicle("29C-222.21", TOW_TRUCK, AVAILABLE),
                            new Vehicle("29C-222.22", SERVICE_VAN, AVAILABLE))),
            new SeedCompany("Cứu hộ Thanh Xuân", "235 Nguyễn Trãi, Q. Thanh Xuân, Hà Nội", "0981000003",
                    20.9930, 105.8100, 15, CompanyStatus.APPROVED, null, "0.9",
                    both(TOWING, ONSITE_REPAIR, TIRE_REPAIR, FUEL_DELIVERY),
                    List.of(new Vehicle("30C-333.31", TOW_TRUCK, AVAILABLE),
                            new Vehicle("30C-333.32", SERVICE_VAN, AVAILABLE))),
            new SeedCompany("Sửa xe lưu động Long Biên", "88 Nguyễn Văn Cừ, Q. Long Biên, Hà Nội", "0981000004",
                    21.0450, 105.8800, 8, CompanyStatus.APPROVED, null, "0.9",
                    only(MOTORBIKE, TIRE_REPAIR, TIRE_REPLACE, FUEL_DELIVERY, ONSITE_REPAIR, JUMP_START),
                    List.of(new Vehicle("29X3-444.41", RescueVehicleKind.MOTORBIKE, AVAILABLE),
                            new Vehicle("29X3-444.42", RescueVehicleKind.MOTORBIKE, AVAILABLE))),
            new SeedCompany("Cứu hộ Hà Đông", "45 Quang Trung, Q. Hà Đông, Hà Nội", "0981000005",
                    20.9720, 105.7780, 12, CompanyStatus.APPROVED, null, "1.0",
                    both(TOWING, BATTERY_REPLACE, LOCKOUT_SERVICE, ONSITE_REPAIR),
                    List.of(new Vehicle("29C-555.51", TOW_TRUCK, AVAILABLE),
                            new Vehicle("29C-555.52", SERVICE_VAN, AVAILABLE))),
            // C6: đã duyệt nhưng mọi xe đang bảo trì → không xuất hiện trong gợi ý (demo BR-03)
            new SeedCompany("Cứu hộ Mỹ Đình", "12 Lê Đức Thọ, Q. Nam Từ Liêm, Hà Nội", "0981000006",
                    21.0200, 105.7700, 10, CompanyStatus.APPROVED, null, "1.0", CAR_FOCUSED,
                    List.of(new Vehicle("29C-666.61", TOW_TRUCK, MAINTENANCE),
                            new Vehicle("29C-666.62", SERVICE_VAN, MAINTENANCE))),
            // C7: chờ duyệt (demo UC-40)
            new SeedCompany("Cứu hộ Tây Hồ", "56 Lạc Long Quân, Q. Tây Hồ, Hà Nội", "0981000007",
                    21.0600, 105.8200, 10, CompanyStatus.PENDING, null, "1.0",
                    both(TIRE_REPAIR, JUMP_START, TOWING),
                    List.of(new Vehicle("29C-777.71", TOW_TRUCK, AVAILABLE))),
            // C8: bị tạm khoá
            new SeedCompany("Cứu hộ Linh Đàm", "Khu đô thị Linh Đàm, Q. Hoàng Mai, Hà Nội", "0981000008",
                    20.9650, 105.8300, 10, CompanyStatus.SUSPENDED, "Tạm khoá do nhiều phản ánh về giá", "1.2",
                    both(TIRE_REPAIR, ONSITE_REPAIR),
                    List.of(new Vehicle("29C-888.81", SERVICE_VAN, AVAILABLE))),
            // C9, C10: hai công ty đã duyệt thêm để danh sách demo đủ 10 công ty
            new SeedCompany("Cứu hộ Đống Đa 365", "78 Tôn Đức Thắng, Q. Đống Đa, Hà Nội", "0981000009",
                    21.0180, 105.8300, 10, CompanyStatus.APPROVED, null, "1.1",
                    both(TIRE_REPAIR, TIRE_REPLACE, BATTERY_REPLACE, JUMP_START, FUEL_DELIVERY),
                    List.of(new Vehicle("30C-999.91", TOW_TRUCK, AVAILABLE),
                            new Vehicle("30C-999.92", SERVICE_VAN, AVAILABLE))),
            new SeedCompany("Cứu hộ Hai Bà Trưng 24h", "210 Minh Khai, Q. Hai Bà Trưng, Hà Nội", "0981000010",
                    21.0000, 105.8650, 6, CompanyStatus.APPROVED, null, "1.0",
                    both(TOWING, TIRE_REPAIR, JUMP_START, LOCKOUT_SERVICE, ONSITE_REPAIR),
                    List.of(new Vehicle("29C-100.01", TOW_TRUCK, AVAILABLE),
                            new Vehicle("29C-100.02", SERVICE_VAN, AVAILABLE))));

    private static final Map<RescueVehicleKind, String> EQUIPMENT = Map.of(
            TOW_TRUCK, "Cần cẩu, dây kéo, càng nâng bánh",
            SERVICE_VAN, "Bộ vá lốp, máy bơm, kích bình, dụng cụ sửa chữa",
            RescueVehicleKind.MOTORBIKE, "Bộ vá lốp xe máy, can xăng 5 lít, kích bình mini");

    private final UserRepository userRepository;
    private final CompanyRepository companyRepository;
    private final OfferedServiceRepository serviceRepository;
    private final RescueVehicleRepository vehicleRepository;
    private final PasswordEncoder passwordEncoder;
    private final HistorySeeder historySeeder;
    private final Clock clock;
    private final boolean enabled;

    public DataSeeder(UserRepository userRepository, CompanyRepository companyRepository,
                      OfferedServiceRepository serviceRepository, RescueVehicleRepository vehicleRepository,
                      PasswordEncoder passwordEncoder, HistorySeeder historySeeder, Clock clock,
                      @Value("${app.seed.enabled:false}") boolean enabled) {
        this.userRepository = userRepository;
        this.companyRepository = companyRepository;
        this.serviceRepository = serviceRepository;
        this.vehicleRepository = vehicleRepository;
        this.passwordEncoder = passwordEncoder;
        this.historySeeder = historySeeder;
        this.clock = clock;
        this.enabled = enabled;
    }

    @Override
    @Transactional
    public void run(ApplicationArguments args) {
        if (enabled) {
            seedIfEmpty();
        }
    }

    @Transactional
    public void seedIfEmpty() {
        // Băm một lần rồi dùng chung: BCrypt chậm có chủ đích, băm 14 lần làm khởi động chậm vô ích
        String hash = passwordEncoder.encode(DEMO_PASSWORD);
        if (userRepository.count() == 0) {
            seedAccounts(hash);
        } else {
            log.info("Bỏ qua seed tài khoản: bảng users đã có dữ liệu");
        }
        if (companyRepository.count() == 0) {
            seedCompanies(hash);
        } else {
            log.info("Bỏ qua seed công ty: bảng companies đã có dữ liệu");
        }
        historySeeder.seedHistory();
    }

    private void seedAccounts(String hash) {
        Instant now = clock.instant();
        for (Account account : ACCOUNTS) {
            userRepository.save(new User(account.fullName(), account.phone(), null, hash, account.role(), now));
        }
        log.info("Đã seed {} tài khoản demo", ACCOUNTS.size());
    }

    private void seedCompanies(String hash) {
        Instant now = clock.instant();
        int seeded = 0;
        for (int i = 0; i < COMPANIES.size(); i++) {
            SeedCompany seed = COMPANIES.get(i);
            int number = i + 1;
            String accountPhone = String.format("09222222%02d", number);
            if (userRepository.existsByPhone(accountPhone)) {
                log.warn("Bỏ qua công ty C{}: SĐT {} đã có tài khoản", number, accountPhone);
                continue;
            }
            // Đăng ký cách nhau vài ngày, C1 sớm nhất — danh sách của admin có thứ tự ổn định
            Instant createdAt = now.minus(Duration.ofDays(60L - 5L * i));
            Company company = new Company(seed.name(), String.format("01010000%02d", number), seed.address(), seed.hotline(),
                    seed.lat(), seed.lng(), seed.radiusKm(), createdAt);
            applyStatus(company, seed);
            companyRepository.save(company);
            userRepository.save(User.companyAccount("Quản lý " + seed.name(), accountPhone, null, hash, company,
                    createdAt));
            BigDecimal factor = new BigDecimal(seed.priceFactor());
            for (Offer offer : seed.offers()) {
                BasePrice price = BASE_PRICES.get(offer.code());
                serviceRepository.save(new OfferedService(company, offer.code(), offer.type(),
                        applyFactor(price.base(offer.type()), factor),
                        applyFactor(price.perKm(offer.type()), factor), true));
            }
            for (Vehicle vehicle : seed.vehicles()) {
                vehicleRepository.save(new RescueVehicle(company, vehicle.plateNo(), vehicle.kind(),
                        EQUIPMENT.get(vehicle.kind()), vehicle.status()));
            }
            seeded++;
        }
        log.info("Đã seed {} công ty kèm tài khoản, bảng giá và xe", seeded);
    }

    /** Đi qua đúng các bước chuyển trạng thái của BR-01, không gán trạng thái trực tiếp. */
    private static void applyStatus(Company company, SeedCompany seed) {
        switch (seed.status()) {
            case PENDING -> { }
            case APPROVED -> company.approve();
            case SUSPENDED -> {
                company.approve();
                company.suspend(seed.statusNote());
            }
            case REJECTED -> company.reject(seed.statusNote());
        }
    }

    /** Giá thật = giá gốc × hệ số công ty, làm tròn nửa lên tới 1 000 đ (mục 5.4). */
    static long applyFactor(long basePrice, BigDecimal factor) {
        return BigDecimal.valueOf(basePrice).multiply(factor)
                .divide(BigDecimal.valueOf(1000), 0, RoundingMode.HALF_UP)
                .multiply(BigDecimal.valueOf(1000))
                .longValueExact();
    }
}
