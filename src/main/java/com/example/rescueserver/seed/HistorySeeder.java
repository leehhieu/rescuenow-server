package com.example.rescueserver.seed;

import static com.example.rescueserver.common.domain.IncidentCategory.ACCIDENT;
import static com.example.rescueserver.common.domain.IncidentCategory.BATTERY;
import static com.example.rescueserver.common.domain.IncidentCategory.ENGINE;
import static com.example.rescueserver.common.domain.IncidentCategory.FUEL;
import static com.example.rescueserver.common.domain.IncidentCategory.LOCKOUT;
import static com.example.rescueserver.common.domain.IncidentCategory.OTHER;
import static com.example.rescueserver.common.domain.IncidentCategory.TIRE;
import static com.example.rescueserver.common.domain.ServiceCode.BATTERY_REPLACE;
import static com.example.rescueserver.common.domain.ServiceCode.FUEL_DELIVERY;
import static com.example.rescueserver.common.domain.ServiceCode.JUMP_START;
import static com.example.rescueserver.common.domain.ServiceCode.LOCKOUT_SERVICE;
import static com.example.rescueserver.common.domain.ServiceCode.ONSITE_REPAIR;
import static com.example.rescueserver.common.domain.ServiceCode.TIRE_REPAIR;
import static com.example.rescueserver.common.domain.ServiceCode.TIRE_REPLACE;
import static com.example.rescueserver.common.domain.ServiceCode.TOWING;
import static com.example.rescueserver.common.domain.Urgency.HIGH;
import static com.example.rescueserver.common.domain.Urgency.LOW;
import static com.example.rescueserver.common.domain.Urgency.MEDIUM;
import static com.example.rescueserver.common.domain.VehicleType.CAR;
import static com.example.rescueserver.common.domain.VehicleType.MOTORBIKE;
import static com.example.rescueserver.location.PresetLocation.BACH_KHOA;
import static com.example.rescueserver.location.PresetLocation.CAU_GIAY;
import static com.example.rescueserver.location.PresetLocation.HA_DONG;
import static com.example.rescueserver.location.PresetLocation.HOAN_KIEM;
import static com.example.rescueserver.location.PresetLocation.HO_TAY;
import static com.example.rescueserver.location.PresetLocation.LINH_DAM;
import static com.example.rescueserver.location.PresetLocation.LONG_BIEN;
import static com.example.rescueserver.location.PresetLocation.MY_DINH;
import static com.example.rescueserver.location.PresetLocation.NGA_TU_SO;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.Comparator;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.stream.IntStream;

import com.example.rescueserver.common.domain.IncidentCategory;
import com.example.rescueserver.common.domain.ServiceCode;
import com.example.rescueserver.common.domain.Urgency;
import com.example.rescueserver.common.domain.VehicleType;
import com.example.rescueserver.common.util.GeoUtils;
import com.example.rescueserver.company.Company;
import com.example.rescueserver.company.OfferedService;
import com.example.rescueserver.company.OfferedServiceRepository;
import com.example.rescueserver.company.RescueVehicle;
import com.example.rescueserver.company.RescueVehicleKind;
import com.example.rescueserver.company.RescueVehicleRepository;
import com.example.rescueserver.company.RescueVehicleStatus;
import com.example.rescueserver.location.PresetLocation;
import com.example.rescueserver.matching.EtaStrategy;
import com.example.rescueserver.matching.PriceCalculator;
import com.example.rescueserver.request.RequestProperties;
import com.example.rescueserver.request.RequestStatus;
import com.example.rescueserver.request.RequestStatusChangedEvent;
import com.example.rescueserver.request.RescueRequest;
import com.example.rescueserver.request.RescueRequestRepository;
import com.example.rescueserver.review.Review;
import com.example.rescueserver.review.ReviewRepository;
import com.example.rescueserver.review.ReviewService;
import com.example.rescueserver.user.User;
import com.example.rescueserver.user.UserRepository;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

/**
 * Lịch sử yêu cầu cứu hộ cho demo và thống kê (Plan/01-du-lieu.md mục 5.5): 20 yêu cầu trong 30 ngày gần nhất, chỉ ở
 * trạng thái kết thúc (12 COMPLETED, 4 CANCELLED, 4 EXPIRED), rải đều 5 người dùng × C1–C5, kèm 10 đánh giá (1 bài vi
 * phạm để demo kiểm duyệt).
 *
 * <p>Mọi yêu cầu đi qua <b>đúng các phương thức nghiệp vụ</b> của entity với mốc thời gian trong quá khứ và phát
 * {@link RequestStatusChangedEvent} như API thật → lịch sử trạng thái, mốc {@code accepted_at}/{@code completed_at},
 * trạng thái xe đều nhất quán; không gán trạng thái thẳng. Khoảng cách, giá, ETA tính bằng chính các hàm của ghép nối.
 * {@code classification_id = NULL} ("nhập trước khi có AI") để không làm sai chỉ số AI. Chỉ chạy khi
 * {@code rescue_requests} trống và đủ tài khoản demo + công ty C1–C5.
 */
@Component
public class HistorySeeder {

    private static final Logger log = LoggerFactory.getLogger(HistorySeeder.class);

    private static final String[] STAFF = {"Trần Văn Bình", "Nguyễn Đức Mạnh", "Lê Quang Huy", "Phạm Văn Tú",
            "Đỗ Minh Khoa"};

    private enum Outcome { COMPLETED, CANCELLED, EXPIRED }

    /**
     * @param user     1–5 → 0911111111…0911111115
     * @param company  1–5 → C1…C5 (tài khoản 0922222201…05)
     * @param acceptAfterMin phút từ lúc tạo tới lúc công ty nhận (COMPLETED)
     * @param workMin  phút từ lúc nhận tới lúc hoàn tất (COMPLETED, 30–90)
     * @param priceAdjustPercent giá cuối = giá dự kiến × (100 + %) / 100, làm tròn tới 1 000
     */
    private record Seed(int user, int company, PresetLocation location, VehicleType vehicleType, ServiceCode service,
                        IncidentCategory category, Urgency urgency, Outcome outcome, int daysAgo, int hourUtc,
                        String description, int acceptAfterMin, int workMin, int priceAdjustPercent,
                        String cancelReason, Integer rating, String comment) {
    }

    private static Seed completed(int user, int company, PresetLocation location, VehicleType type, ServiceCode service,
                                  IncidentCategory category, Urgency urgency, int daysAgo, int hour, String description,
                                  int acceptAfterMin, int workMin, int priceAdjustPercent, Integer rating,
                                  String comment) {
        return new Seed(user, company, location, type, service, category, urgency, Outcome.COMPLETED, daysAgo, hour,
                description, acceptAfterMin, workMin, priceAdjustPercent, null, rating, comment);
    }

    private static Seed cancelled(int user, int company, PresetLocation location, VehicleType type,
                                  ServiceCode service, IncidentCategory category, Urgency urgency, int daysAgo,
                                  int hour, String description, String reason) {
        return new Seed(user, company, location, type, service, category, urgency, Outcome.CANCELLED, daysAgo, hour,
                description, 0, 0, 0, reason, null, null);
    }

    private static Seed expired(int user, int company, PresetLocation location, VehicleType type, ServiceCode service,
                                IncidentCategory category, Urgency urgency, int daysAgo, int hour,
                                String description) {
        return new Seed(user, company, location, type, service, category, urgency, Outcome.EXPIRED, daysAgo, hour,
                description, 0, 0, 0, null, null, null);
    }

    /** Bài vi phạm (quảng cáo) để demo UC-42; điểm vẫn trong 3–5 như các bài khác. */
    static final String VIOLATING_COMMENT =
            "QUẢNG CÁO: mua lốp giá sỉ tại shop ABC, nhắn Zalo 09xx để được giảm 50%!!! Dịch vụ ở đây thì như ***";

    // Mỗi dòng đã kiểm: công ty bán đúng (dịch vụ, loại xe) và điểm sự cố nằm trong bán kính công ty.
    private static final List<Seed> SEEDS = List.of(
            completed(1, 1, HOAN_KIEM, MOTORBIKE, TIRE_REPAIR, TIRE, MEDIUM, 28, 2,
                    "Xe máy bị đinh đâm thủng lốp sau ở phố Hàng Bài, không đi tiếp được.",
                    8, 35, 0, 5, "Đến nhanh, vá lốp cẩn thận"),
            completed(2, 2, CAU_GIAY, CAR, BATTERY_REPLACE, BATTERY, MEDIUM, 27, 1,
                    "Ô tô để qua đêm sáng ra đề không nổ, đèn táp lô mờ, chắc hỏng ắc quy.",
                    12, 45, 10, 4, "Thay ắc quy nhanh, giá hơi cao"),
            completed(3, 3, NGA_TU_SO, MOTORBIKE, FUEL_DELIVERY, FUEL, LOW, 25, 10,
                    "Xe máy hết xăng giữa đường Láng, gần đó không có cây xăng nào.",
                    6, 30, 0, 5, "Mang xăng tới rất nhanh"),
            completed(4, 4, LONG_BIEN, MOTORBIKE, TIRE_REPLACE, TIRE, MEDIUM, 24, 3,
                    "Lốp trước xe máy bị rách một đường dài, cần thay lốp mới.",
                    15, 50, 15, 4, "Nhân viên nhiệt tình"),
            completed(5, 5, HA_DONG, CAR, TOWING, ENGINE, HIGH, 22, 12,
                    "Ô tô bốc khói ở nắp capo rồi chết máy trên đường Quang Trung, cần kéo về gara.",
                    10, 90, 5, 3, "Kéo xe ổn nhưng đến hơi muộn"),
            cancelled(1, 3, BACH_KHOA, CAR, ONSITE_REPAIR, ENGINE, MEDIUM, 21, 4,
                    "Ô tô báo đèn check engine, máy rung mạnh khi chạy chậm.", "Đã tự gọi được thợ quen"),
            completed(2, 1, HO_TAY, MOTORBIKE, JUMP_START, BATTERY, MEDIUM, 20, 11,
                    "Xe máy để lâu không đi, bấm đề không lên, đạp cần khởi động cũng không nổ.",
                    9, 30, 0, 5, "Kích bình xong xe nổ ngay"),
            expired(3, 2, MY_DINH, CAR, LOCKOUT_SERVICE, LOCKOUT, LOW, 19, 14,
                    "Để quên chìa khoá trong ô tô, cửa đã tự khoá ở bãi đỗ sân vận động."),
            completed(4, 5, LINH_DAM, MOTORBIKE, ONSITE_REPAIR, ENGINE, MEDIUM, 18, 9,
                    "Xe máy đang đi thì tắt máy, đề lại nổ được vài giây rồi lại tắt.",
                    14, 60, 20, 4, "Sửa được tại chỗ, không phải dắt xe"),
            cancelled(5, 4, HOAN_KIEM, MOTORBIKE, FUEL_DELIVERY, FUEL, LOW, 17, 13,
                    "Xe máy hết xăng ở phố cổ, dắt mãi chưa thấy cây xăng.", "Đã tìm được cây xăng gần đó"),
            completed(1, 5, MY_DINH, CAR, BATTERY_REPLACE, BATTERY, MEDIUM, 15, 2,
                    "Ô tô không khởi động được, ắc quy đã dùng hơn bốn năm.",
                    11, 40, 0, 4, "Ắc quy chính hãng, có bảo hành"),
            completed(2, 3, LINH_DAM, MOTORBIKE, TIRE_REPAIR, TIRE, MEDIUM, 14, 10,
                    "Xe máy xịt lốp sau, bơm vào một lúc lại xẹp.",
                    7, 30, -10, 5, "Giá rẻ, làm nhanh"),
            expired(3, 1, BACH_KHOA, CAR, ONSITE_REPAIR, OTHER, MEDIUM, 13, 15,
                    "Ô tô có tiếng kêu lạ ở gầm xe mỗi khi phanh, không dám đi tiếp."),
            completed(4, 2, NGA_TU_SO, CAR, TIRE_REPLACE, TIRE, MEDIUM, 12, 3,
                    "Ô tô nổ lốp trước bên phải trên đường Trường Chinh, có lốp dự phòng nhưng không có dụng cụ.",
                    13, 35, 0, 3, VIOLATING_COMMENT),
            completed(5, 3, HA_DONG, CAR, TOWING, ACCIDENT, HIGH, 10, 8,
                    "Va chạm nhẹ với xe máy, đầu xe móp, két nước rò rỉ, không ai bị thương.",
                    9, 75, 10, null, null),
            expired(1, 4, LONG_BIEN, MOTORBIKE, ONSITE_REPAIR, ENGINE, MEDIUM, 8, 16,
                    "Xe máy kêu to ở bánh sau, xích chùng và hay bị tuột."),
            cancelled(2, 5, HA_DONG, MOTORBIKE, LOCKOUT_SERVICE, LOCKOUT, LOW, 6, 12,
                    "Mất chìa khoá xe máy ở siêu thị, cần mở khoá và làm chìa mới.",
                    "Người nhà đã mang chìa dự phòng tới"),
            completed(3, 4, LONG_BIEN, MOTORBIKE, JUMP_START, BATTERY, MEDIUM, 5, 1,
                    "Xe máy để ngoài trời mưa mấy hôm, bấm đề không ăn.",
                    8, 30, 0, null, null),
            expired(4, 1, HOAN_KIEM, CAR, FUEL_DELIVERY, FUEL, LOW, 3, 17,
                    "Ô tô báo hết xăng, đã tấp vào lề đường gần hồ."),
            cancelled(5, 2, CAU_GIAY, MOTORBIKE, TOWING, ACCIDENT, HIGH, 2, 9,
                    "Xe máy bị xe khác quệt đổ, gãy càng trước, người không sao.", "Bên kia đã gọi cứu hộ giúp"));

    private final RescueRequestRepository requestRepository;
    private final ReviewRepository reviewRepository;
    private final ReviewService reviewService;
    private final UserRepository userRepository;
    private final OfferedServiceRepository serviceRepository;
    private final RescueVehicleRepository vehicleRepository;
    private final PriceCalculator priceCalculator;
    private final EtaStrategy etaStrategy;
    private final RequestProperties requestProperties;
    private final ApplicationEventPublisher events;
    private final Clock clock;

    public HistorySeeder(RescueRequestRepository requestRepository, ReviewRepository reviewRepository,
                         ReviewService reviewService, UserRepository userRepository,
                         OfferedServiceRepository serviceRepository, RescueVehicleRepository vehicleRepository,
                         PriceCalculator priceCalculator, EtaStrategy etaStrategy,
                         RequestProperties requestProperties, ApplicationEventPublisher events, Clock clock) {
        this.requestRepository = requestRepository;
        this.reviewRepository = reviewRepository;
        this.reviewService = reviewService;
        this.userRepository = userRepository;
        this.serviceRepository = serviceRepository;
        this.vehicleRepository = vehicleRepository;
        this.priceCalculator = priceCalculator;
        this.etaStrategy = etaStrategy;
        this.requestProperties = requestProperties;
        this.events = events;
        this.clock = clock;
    }

    @Transactional
    public void seedHistory() {
        if (requestRepository.count() > 0) {
            log.info("Bỏ qua seed lịch sử: bảng rescue_requests đã có dữ liệu");
            return;
        }
        Optional<List<User>> users = findAll("091111111", 5);
        Optional<List<User>> companyAccounts = findAll("092222220", 5);
        if (users.isEmpty() || companyAccounts.isEmpty()) {
            log.warn("Bỏ qua seed lịch sử: thiếu tài khoản demo 0911111111…15 hoặc công ty C1–C5");
            return;
        }
        Instant today = clock.instant().truncatedTo(ChronoUnit.DAYS);
        Set<Company> reviewed = new LinkedHashSet<>();
        for (int i = 0; i < SEEDS.size(); i++) {
            Seed seed = SEEDS.get(i);
            User user = users.get().get(seed.user() - 1);
            User account = companyAccounts.get().get(seed.company() - 1);
            RescueRequest request = seedOne(seed, user, account, today, STAFF[i % STAFF.length]);
            if (seed.rating() != null) {
                reviewRepository.save(new Review(request, seed.rating(), seed.comment(),
                        request.getCompletedAt().plus(Duration.ofHours(2))));
                reviewed.add(account.getCompany());
            }
        }
        reviewRepository.flush();
        reviewed.forEach(reviewService::recalculate);
        log.info("Đã seed {} yêu cầu lịch sử và {} đánh giá", SEEDS.size(), reviewRepository.count());
    }

    private RescueRequest seedOne(Seed seed, User user, User account, Instant today, String staff) {
        Company company = account.getCompany();
        PresetLocation location = seed.location();
        OfferedService offered = serviceRepository
                .findByCompanyIdAndServiceCodeAndVehicleType(company.getId(), seed.service(), seed.vehicleType())
                .orElseThrow(() -> new IllegalStateException("Seed lịch sử sai: " + company.getName()
                        + " không có dịch vụ " + seed.service() + " cho " + seed.vehicleType()));
        double distanceKm = GeoUtils.roundKm(GeoUtils.distanceKm(company.getLat(), company.getLng(),
                location.lat(), location.lng()));
        long estimatedPrice = priceCalculator.estimate(offered.getBasePrice(), offered.getPricePerKm(), distanceKm);
        int eta = etaStrategy.etaMinutes(distanceKm);
        Instant createdAt = today.minus(Duration.ofDays(seed.daysAgo())).plus(Duration.ofHours(seed.hourUtc()));

        RescueRequest request = requestRepository.save(new RescueRequest(user, company, null,
                new RescueRequest.Incident(seed.vehicleType(), seed.description(), location.lat(), location.lng(),
                        location.displayName(), seed.category(), seed.urgency(), seed.service()),
                new RescueRequest.Quote(distanceKm, estimatedPrice, eta), createdAt));
        publish(request, null, user.getId(), null);

        switch (seed.outcome()) {
            case COMPLETED -> {
                Instant acceptedAt = createdAt.plus(Duration.ofMinutes(seed.acceptAfterMin()));
                request.accept(pickVehicle(company, seed.service()), staff, eta, acceptedAt);
                publish(request, RequestStatus.PENDING, account.getId(), null);
                // Đến nơi sau ETA nhưng luôn trước lúc hoàn tất ít nhất 10 phút
                request.start(acceptedAt.plus(Duration.ofMinutes(Math.min(eta, seed.workMin() - 10))));
                publish(request, RequestStatus.ACCEPTED, account.getId(), null);
                request.complete(finalPrice(estimatedPrice, seed.priceAdjustPercent()),
                        acceptedAt.plus(Duration.ofMinutes(seed.workMin())));
                publish(request, RequestStatus.IN_PROGRESS, account.getId(), "Đã thu tiền mặt");
            }
            case CANCELLED -> {
                request.cancel(createdAt.plus(Duration.ofMinutes(3)));
                publish(request, RequestStatus.PENDING, user.getId(), seed.cancelReason());
            }
            case EXPIRED -> {
                // Job kiểm mỗi 30 giây → hết hạn ngay sau mốc chờ
                request.expire(createdAt.plus(requestProperties.pendingTimeout()).plusSeconds(30));
                publish(request, RequestStatus.PENDING, null, "Quá thời gian chờ");
            }
        }
        return request;
    }

    private void publish(RescueRequest request, RequestStatus from, Long actorId, String note) {
        events.publishEvent(RequestStatusChangedEvent.of(request, from, actorId, note));
    }

    /** Kéo xe dùng xe cẩu nếu có, việc khác ưu tiên xe sửa chữa lưu động; xe phải đang sẵn sàng. */
    private RescueVehicle pickVehicle(Company company, ServiceCode service) {
        RescueVehicleKind preferred = service == TOWING ? RescueVehicleKind.TOW_TRUCK : RescueVehicleKind.SERVICE_VAN;
        return vehicleRepository.findByCompanyIdOrderByPlateNoAsc(company.getId()).stream()
                .filter(v -> v.getStatus() == RescueVehicleStatus.AVAILABLE)
                .min(Comparator.comparing((RescueVehicle v) -> v.getVehicleKind() != preferred))
                .orElseThrow(() -> new IllegalStateException("Seed lịch sử sai: " + company.getName()
                        + " không có xe sẵn sàng"));
    }

    static long finalPrice(long estimated, int adjustPercent) {
        return BigDecimal.valueOf(estimated).multiply(BigDecimal.valueOf(100L + adjustPercent))
                .divide(BigDecimal.valueOf(100_000), 0, RoundingMode.HALF_UP)
                .multiply(BigDecimal.valueOf(1000)).longValueExact();
    }

    /** Tài khoản {@code prefix + 1 … prefix + n} theo đúng thứ tự; thiếu bất kỳ tài khoản nào → rỗng. */
    private Optional<List<User>> findAll(String prefix, int n) {
        List<Optional<User>> found = IntStream.rangeClosed(1, n)
                .mapToObj(i -> userRepository.findByPhone(prefix + i)).toList();
        if (found.stream().anyMatch(Optional::isEmpty)) {
            return Optional.empty();
        }
        return Optional.of(found.stream().map(Optional::get).toList());
    }
}
