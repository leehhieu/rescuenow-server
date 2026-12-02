package com.example.rescueserver.request;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.function.BiConsumer;
import java.util.stream.Stream;

import com.example.rescueserver.common.domain.IncidentCategory;
import com.example.rescueserver.common.domain.ServiceCode;
import com.example.rescueserver.common.domain.Urgency;
import com.example.rescueserver.common.domain.VehicleType;
import com.example.rescueserver.common.error.ErrorCode;
import com.example.rescueserver.company.Company;
import com.example.rescueserver.company.RescueVehicle;
import com.example.rescueserver.company.RescueVehicleKind;
import com.example.rescueserver.company.RescueVehicleStatus;
import com.example.rescueserver.user.Role;
import com.example.rescueserver.user.User;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;

/**
 * State pattern của {@link RescueRequest}: bảng 6 trạng thái × 5 hành động = 30 ca. Đúng 5 ca hợp lệ đổi trạng thái
 * (và đặt mốc thời gian); 25 ca còn lại ném {@link InvalidStateTransitionException} và không đổi gì.
 */
class RequestStateTest {

    private static final Instant T0 = Instant.parse("2026-12-01T03:00:00Z");
    private static final Instant NOW = T0.plus(Duration.ofMinutes(30));

    enum Action { ACCEPT, START, COMPLETE, CANCEL, EXPIRE }

    private static final Map<RequestStatus, Map<Action, RequestStatus>> VALID = Map.of(
            RequestStatus.PENDING, Map.of(
                    Action.ACCEPT, RequestStatus.ACCEPTED,
                    Action.CANCEL, RequestStatus.CANCELLED,
                    Action.EXPIRE, RequestStatus.EXPIRED),
            RequestStatus.ACCEPTED, Map.of(Action.START, RequestStatus.IN_PROGRESS),
            RequestStatus.IN_PROGRESS, Map.of(Action.COMPLETE, RequestStatus.COMPLETED));

    /** Yêu cầu + xe dùng trong một ca. */
    private record Fixture(RescueRequest request, RescueVehicle vehicle) {
    }

    private static Fixture fixture() {
        Company company = new Company("Cứu hộ Thử", "0101000001", "1 Đường Thử, Hà Nội", "0981000000",
                21.0, 105.8, 10, T0);
        company.approve();
        User user = new User("Người dùng thử", "0911111111", null, "hash", Role.USER, T0);
        RescueRequest request = new RescueRequest(user, company, null,
                new RescueRequest.Incident(VehicleType.MOTORBIKE, "Xe máy bị thủng lốp", 21.0, 105.8,
                        "ĐH Bách khoa Hà Nội", IncidentCategory.TIRE, Urgency.MEDIUM, ServiceCode.TIRE_REPAIR),
                new RescueRequest.Quote(3.7, 64_000, 14), T0);
        RescueVehicle vehicle = new RescueVehicle(company, "29C-123.45", RescueVehicleKind.SERVICE_VAN, null,
                RescueVehicleStatus.AVAILABLE);
        return new Fixture(request, vehicle);
    }

    /** Đưa yêu cầu tới trạng thái cần bằng chính các hành động nghiệp vụ (mốc T0 + vài phút). */
    private static Fixture inState(RequestStatus status) {
        Fixture f = fixture();
        RescueRequest r = f.request();
        Instant t = T0.plus(Duration.ofMinutes(5));
        switch (status) {
            case PENDING -> { }
            case ACCEPTED -> r.accept(f.vehicle(), "Trần Văn Bình", 15, t);
            case IN_PROGRESS -> {
                r.accept(f.vehicle(), "Trần Văn Bình", 15, t);
                r.start(t.plus(Duration.ofMinutes(10)));
            }
            case COMPLETED -> {
                r.accept(f.vehicle(), "Trần Văn Bình", 15, t);
                r.start(t.plus(Duration.ofMinutes(10)));
                r.complete(70_000, t.plus(Duration.ofMinutes(20)));
            }
            case CANCELLED -> r.cancel(t);
            case EXPIRED -> r.expire(t);
        }
        assertThat(r.getStatus()).isEqualTo(status);
        return f;
    }

    private static final Map<Action, BiConsumer<Fixture, Instant>> PERFORM = Map.of(
            Action.ACCEPT, (f, now) -> f.request().accept(f.vehicle(), "Nguyễn Văn Cường", 20, now),
            Action.START, (f, now) -> f.request().start(now),
            Action.COMPLETE, (f, now) -> f.request().complete(80_000, now),
            Action.CANCEL, (f, now) -> f.request().cancel(now),
            Action.EXPIRE, (f, now) -> f.request().expire(now));

    static Stream<Arguments> allCombinations() {
        List<Arguments> cases = new ArrayList<>();
        for (RequestStatus status : RequestStatus.values()) {
            for (Action action : Action.values()) {
                cases.add(Arguments.of(status, action));
            }
        }
        return cases.stream();
    }

    @ParameterizedTest(name = "{0} + {1}")
    @MethodSource("allCombinations")
    void transitionTable(RequestStatus from, Action action) {
        Fixture f = inState(from);
        RequestStatus expected = VALID.getOrDefault(from, Map.of()).get(action);

        if (expected != null) {
            PERFORM.get(action).accept(f, NOW);
            assertThat(f.request().getStatus()).isEqualTo(expected);
            assertThat(f.request().getUpdatedAt()).isEqualTo(NOW);
        } else {
            Instant updatedBefore = f.request().getUpdatedAt();
            RescueVehicleStatus vehicleBefore = f.vehicle().getStatus();
            assertThatThrownBy(() -> PERFORM.get(action).accept(f, NOW))
                    .isInstanceOf(InvalidStateTransitionException.class)
                    .hasMessageContaining(from.label())
                    .satisfies(e -> assertThat(((InvalidStateTransitionException) e).code())
                            .isEqualTo(ErrorCode.INVALID_STATE_TRANSITION));
            assertThat(f.request().getStatus()).isEqualTo(from);
            assertThat(f.request().getUpdatedAt()).isEqualTo(updatedBefore);
            assertThat(f.vehicle().getStatus()).isEqualTo(vehicleBefore);
        }
    }

    @Test
    void exactlyFiveValidTransitions() {
        assertThat(VALID.values().stream().mapToInt(Map::size).sum()).isEqualTo(5);
    }

    @Test
    void accept_assignsVehicleStaffEta_setsAcceptedAt_andVehicleBusy() {
        Fixture f = inState(RequestStatus.PENDING);

        f.request().accept(f.vehicle(), "Trần Văn Bình", 20, NOW);

        assertThat(f.request().getVehicle()).isSameAs(f.vehicle());
        assertThat(f.request().getStaffName()).isEqualTo("Trần Văn Bình");
        assertThat(f.request().getEtaMinutes()).isEqualTo(20);
        assertThat(f.request().getAcceptedAt()).isEqualTo(NOW);
        assertThat(f.request().getExpectedArrivalAt()).isEqualTo(NOW.plus(Duration.ofMinutes(20)));
        assertThat(f.vehicle().getStatus()).isEqualTo(RescueVehicleStatus.BUSY);
    }

    @Test
    void accept_withVehicleNotAvailable_throws422_andRequestStaysPending() {
        Fixture f = inState(RequestStatus.PENDING);
        RescueVehicle maintenance = new RescueVehicle(f.vehicle().getCompany(), "29C-999.99",
                RescueVehicleKind.TOW_TRUCK, null, RescueVehicleStatus.MAINTENANCE);

        assertThatThrownBy(() -> f.request().accept(maintenance, "Trần Văn Bình", 20, NOW))
                .satisfies(e -> assertThat(((com.example.rescueserver.common.error.ApiException) e).code())
                        .isEqualTo(ErrorCode.VEHICLE_NOT_AVAILABLE));
        assertThat(f.request().getStatus()).isEqualTo(RequestStatus.PENDING);
        assertThat(f.request().getAcceptedAt()).isNull();
    }

    @Test
    void complete_recordsFinalPrice_setsCompletedAt_andFreesVehicle() {
        Fixture f = inState(RequestStatus.IN_PROGRESS);

        f.request().complete(75_000, NOW);

        assertThat(f.request().getFinalPrice()).isEqualTo(75_000);
        assertThat(f.request().getCompletedAt()).isEqualTo(NOW);
        assertThat(f.vehicle().getStatus()).isEqualTo(RescueVehicleStatus.AVAILABLE);
    }

    @Test
    void cancelAndExpire_doNotSetAcceptedOrCompletedAt() {
        Fixture cancelled = inState(RequestStatus.CANCELLED);
        Fixture expired = inState(RequestStatus.EXPIRED);

        assertThat(cancelled.request().getAcceptedAt()).isNull();
        assertThat(expired.request().getCompletedAt()).isNull();
        assertThat(cancelled.request().isOpen()).isFalse();
    }

    @Test
    void errorMessage_namesActionAndCurrentStatus() {
        Fixture f = inState(RequestStatus.ACCEPTED);

        assertThatThrownBy(() -> f.request().cancel(NOW))
                .hasMessage("Không thể huỷ khi yêu cầu đang ở trạng thái \"Đã tiếp nhận\"");
    }
}
