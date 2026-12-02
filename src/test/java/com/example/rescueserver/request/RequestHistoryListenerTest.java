package com.example.rescueserver.request;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.Instant;
import java.util.List;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.transaction.annotation.Transactional;

/** Observer: mỗi lần chuyển trạng thái ghi đúng một dòng lịch sử (from, to, actor, note, thời điểm). */
class RequestHistoryListenerTest extends RequestTestBase {

    @Autowired
    private ApplicationEventPublisher events;

    @Test
    void eachTransitionWritesExactlyOneRow_withActorAndNote() throws Exception {
        UserFixture user = user("0911111111");
        CompanyFixture company = company("0922222201");
        long id = createRequest(user, company);
        String base = "/api/company/requests/" + id;

        call(post(base + "/accept"), company.token(), acceptBody(company.vehicle().getId(), null))
                .andExpect(status().isOk());
        call(post(base + "/start"), company.token(), null).andExpect(status().isOk());
        call(post(base + "/complete"), company.token(), "{\"finalPrice\": 50000, \"note\": \"Đã vá\"}")
                .andExpect(status().isOk());

        List<RequestStatusHistory> rows = historyRepository.findTimeline(id);
        assertThat(rows).extracting(RequestStatusHistory::getFromStatus)
                .containsExactly(null, RequestStatus.PENDING, RequestStatus.ACCEPTED, RequestStatus.IN_PROGRESS);
        assertThat(rows).extracting(RequestStatusHistory::getToStatus)
                .containsExactly(RequestStatus.PENDING, RequestStatus.ACCEPTED, RequestStatus.IN_PROGRESS,
                        RequestStatus.COMPLETED);
        assertThat(rows).extracting(h -> h.getActor().getId())
                .containsExactly(user.user().getId(), company.account().getId(), company.account().getId(),
                        company.account().getId());
        assertThat(rows).extracting(RequestStatusHistory::getNote).containsExactly(null, null, null, "Đã vá");

        RescueRequest request = requestRepository.findById(id).orElseThrow();
        assertThat(rows.get(1).getCreatedAt()).isEqualTo(request.getAcceptedAt());
        assertThat(rows.get(3).getCreatedAt()).isEqualTo(request.getCompletedAt());
    }

    @Test
    @Transactional
    void systemEvent_writesNullActor() throws Exception {
        UserFixture user = user("0911111111");
        long id = createRequest(user, company("0922222201"));
        Instant at = clock.instant().plusSeconds(300);   // sau lúc tạo → là dòng cuối của dòng thời gian

        events.publishEvent(new RequestStatusChangedEvent(id, RequestStatus.PENDING, RequestStatus.EXPIRED, null,
                "Quá thời gian chờ", at));

        RequestStatusHistory last = historyRepository.findTimeline(id).getLast();
        assertThat(last.getActor()).isNull();
        assertThat(last.getToStatus()).isEqualTo(RequestStatus.EXPIRED);
        assertThat(last.getNote()).isEqualTo("Quá thời gian chờ");
        assertThat(last.getCreatedAt()).isEqualTo(at);
    }
}
