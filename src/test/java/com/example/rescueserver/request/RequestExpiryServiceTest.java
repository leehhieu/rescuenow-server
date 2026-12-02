package com.example.rescueserver.request;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.Duration;
import java.time.Instant;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

/** BR-06: thời gian chờ mặc định 5 phút; thời điểm "bây giờ" truyền vào service nên test không phải chờ. */
class RequestExpiryServiceTest extends RequestTestBase {

    @Autowired
    private RequestExpiryService expiryService;

    private UserFixture user;
    private CompanyFixture company;

    @BeforeEach
    void setUp() {
        user = user("0911111111");
        company = company("0922222201");
    }

    private Instant createdAt(long id) {
        return requestRepository.findById(id).orElseThrow().getCreatedAt();
    }

    @Test
    void overduePending_becomesExpired_withSystemHistory() throws Exception {
        long id = createRequest(user, company);
        Instant now = createdAt(id).plus(Duration.ofMinutes(5)).plusSeconds(1);

        assertThat(expiryService.expireOverdue(now)).isEqualTo(1);

        RescueRequest request = requestRepository.findById(id).orElseThrow();
        assertThat(request.getStatus()).isEqualTo(RequestStatus.EXPIRED);
        assertThat(request.getUpdatedAt()).isEqualTo(now);
        RequestStatusHistory last = historyRepository.findTimeline(id).getLast();
        assertThat(last.getFromStatus()).isEqualTo(RequestStatus.PENDING);
        assertThat(last.getToStatus()).isEqualTo(RequestStatus.EXPIRED);
        assertThat(last.getActor()).isNull();
        assertThat(last.getNote()).isEqualTo("Quá thời gian chờ");
    }

    @Test
    void notYetOverdue_staysPending() throws Exception {
        long id = createRequest(user, company);

        assertThat(expiryService.expireOverdue(createdAt(id).plus(Duration.ofMinutes(4)))).isZero();

        assertThat(statusOf(id)).isEqualTo(RequestStatus.PENDING);
        assertThat(historyRepository.findTimeline(id)).hasSize(1);
    }

    @Test
    void oldAcceptedRequest_isNotTouched() throws Exception {
        long id = createRequest(user, company);
        call(post("/api/company/requests/" + id + "/accept"), company.token(),
                acceptBody(company.vehicle().getId(), null))
                .andExpect(status().isOk());

        assertThat(expiryService.expireOverdue(createdAt(id).plus(Duration.ofHours(2)))).isZero();
        assertThat(statusOf(id)).isEqualTo(RequestStatus.ACCEPTED);
    }

    @Test
    void afterExpiry_userCanCreateNewRequest_BR04() throws Exception {
        long id = createRequest(user, company);
        expiryService.expireOverdue(createdAt(id).plus(Duration.ofMinutes(6)));

        postCreate(user.token(), company.company().getId()).andExpect(status().isCreated());
    }

    @Test
    void onlyOverdueOnesExpire_boundaryIsStrict() throws Exception {
        long old = createRequest(user, company);
        UserFixture other = user("0911111112");
        long recent = createRequest(other, company);
        assertThat(createdAt(old)).isBefore(createdAt(recent));
        // Mốc cắt = đúng created_at của "recent": điều kiện created_at < mốc cắt → "recent" chưa quá hạn
        Instant now = createdAt(recent).plus(Duration.ofMinutes(5));

        assertThat(expiryService.expireOverdue(now)).isEqualTo(1);

        assertThat(statusOf(old)).isEqualTo(RequestStatus.EXPIRED);
        assertThat(statusOf(recent)).isEqualTo(RequestStatus.PENDING);
    }
}
