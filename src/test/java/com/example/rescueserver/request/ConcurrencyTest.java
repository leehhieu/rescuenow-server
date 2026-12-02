package com.example.rescueserver.request;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.example.rescueserver.auth.CurrentUser;
import com.example.rescueserver.company.RescueVehicleStatus;
import com.example.rescueserver.request.dto.AcceptRequest;
import com.example.rescueserver.user.Role;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.orm.ObjectOptimisticLockingFailureException;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.TransactionDefinition;
import org.springframework.transaction.support.TransactionTemplate;

/**
 * BR-07: người dùng huỷ và công ty nhận <b>cùng một phiên bản</b> của yêu cầu. Dựng xen kẽ bằng hai transaction:
 * transaction ngoài đọc yêu cầu (phiên bản 0), transaction trong (REQUIRES_NEW) của bên kia commit trước (phiên bản 1),
 * rồi transaction ngoài ghi trên dữ liệu cũ → {@code @Version} chặn: một bên thành công, bên kia nhận
 * {@link ObjectOptimisticLockingFailureException} — {@code GlobalExceptionHandler} trả 409 {@code CONCURRENT_UPDATE}
 * (đã có test trong {@code GlobalExceptionHandlerTest}).
 */
class ConcurrencyTest extends RequestTestBase {

    @Autowired
    private RescueRequestService userService;
    @Autowired
    private RequestHandlingService handlingService;
    @Autowired
    private PlatformTransactionManager transactionManager;

    private UserFixture user;
    private CompanyFixture company;
    private CurrentUser userCaller;
    private CurrentUser companyCaller;
    private long requestId;

    @BeforeEach
    void setUp() throws Exception {
        user = user("0911111111");
        company = company("0922222201");
        userCaller = new CurrentUser(user.user().getId(), Role.USER, null);
        companyCaller = new CurrentUser(company.account().getId(), Role.COMPANY, company.company().getId());
        requestId = createRequest(user, company);
    }

    private TransactionTemplate outer() {
        return new TransactionTemplate(transactionManager);
    }

    private TransactionTemplate inner() {
        TransactionTemplate template = new TransactionTemplate(transactionManager);
        template.setPropagationBehavior(TransactionDefinition.PROPAGATION_REQUIRES_NEW);
        return template;
    }

    private AcceptRequest acceptRequest() {
        return new AcceptRequest(company.vehicle().getId(), "Trần Văn Bình", null);
    }

    @Test
    void userCancelsFirst_companyAcceptOnStaleVersion_fails_andCancelWins() {
        assertThatThrownBy(() -> outer().executeWithoutResult(tx -> {
            requestRepository.findById(requestId).orElseThrow();   // công ty mở yêu cầu: phiên bản 0
            inner().executeWithoutResult(tx2 -> userService.cancel(userCaller, requestId, "Đổi ý"));
            handlingService.accept(companyCaller, requestId, acceptRequest());
        })).isInstanceOf(ObjectOptimisticLockingFailureException.class);

        assertThat(statusOf(requestId)).isEqualTo(RequestStatus.CANCELLED);
        assertThat(vehicleRepository.findById(company.vehicle().getId()).orElseThrow().getStatus())
                .isEqualTo(RescueVehicleStatus.AVAILABLE);   // phần nhận việc đã rollback
        assertThat(historyRepository.findTimeline(requestId)).extracting(RequestStatusHistory::getToStatus)
                .containsExactly(RequestStatus.PENDING, RequestStatus.CANCELLED);
    }

    @Test
    void companyAcceptsFirst_userCancelOnStaleVersion_fails_andAcceptWins() {
        assertThatThrownBy(() -> outer().executeWithoutResult(tx -> {
            requestRepository.findById(requestId).orElseThrow();   // người dùng mở yêu cầu: phiên bản 0
            inner().executeWithoutResult(tx2 -> handlingService.accept(companyCaller, requestId, acceptRequest()));
            userService.cancel(userCaller, requestId, "Đổi ý");
        })).isInstanceOf(ObjectOptimisticLockingFailureException.class);

        assertThat(statusOf(requestId)).isEqualTo(RequestStatus.ACCEPTED);
        assertThat(historyRepository.findTimeline(requestId)).extracting(RequestStatusHistory::getToStatus)
                .containsExactly(RequestStatus.PENDING, RequestStatus.ACCEPTED);
    }
}
