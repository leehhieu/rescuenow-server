package com.example.rescueserver.review;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.example.rescueserver.company.Company;
import com.example.rescueserver.request.RequestTestBase;
import com.example.rescueserver.user.Role;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

/** UC-15, UC-42 · BR-08: đánh giá sau hoàn tất, điểm công ty tính lại khi tạo / ẩn / hiện. */
class ReviewServiceTest extends RequestTestBase {

    private CompanyFixture company;
    private String adminToken;

    @BeforeEach
    void setUp() {
        company = company("0922222201");
        adminToken = tokenFor(createUser("0900000001", Role.ADMIN));
    }

    /** Một người dùng mới đi trọn vòng tới COMPLETED; trả về {user, requestId}. */
    private record Done(UserFixture user, long requestId) {
    }

    private Done completedRequest(String phone) throws Exception {
        UserFixture user = user(phone);
        long id = createRequest(user, company);
        String base = "/api/company/requests/" + id;
        call(post(base + "/accept"), company.token(), acceptBody(company.vehicle().getId(), null))
                .andExpect(status().isOk());
        call(post(base + "/start"), company.token(), null).andExpect(status().isOk());
        call(post(base + "/complete"), company.token(), "{\"finalPrice\": 50000}").andExpect(status().isOk());
        return new Done(user, id);
    }

    private long review(Done done, int rating, String comment) throws Exception {
        String body = call(post("/api/requests/" + done.requestId() + "/review"), done.user().token(),
                "{\"rating\": %d, \"comment\": %s}".formatted(rating, comment == null ? "null" : "\"" + comment + "\""))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        return Long.parseLong(body.replaceFirst("^\\{\"id\"\\s*:\\s*(\\d+).*", "$1"));
    }

    private Company reloadCompany() {
        return companyRepository.findById(company.company().getId()).orElseThrow();
    }

    @Test
    void reviewBeforeCompleted_returns422_BR08() throws Exception {
        UserFixture user = user("0911111111");
        long id = createRequest(user, company);

        call(post("/api/requests/" + id + "/review"), user.token(), "{\"rating\": 5}")
                .andExpect(status().isUnprocessableContent())
                .andExpect(jsonPath("$.code").value("REVIEW_NOT_ALLOWED"));
    }

    @Test
    void secondReview_returns409_BR08() throws Exception {
        Done done = completedRequest("0911111111");
        review(done, 5, "Tốt");

        call(post("/api/requests/" + done.requestId() + "/review"), done.user().token(), "{\"rating\": 4}")
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("DUPLICATE"))
                .andExpect(jsonPath("$.message").value("Bạn đã đánh giá yêu cầu này"));
    }

    @Test
    void ratingOutOfRange_andLongComment_return400() throws Exception {
        Done done = completedRequest("0911111111");
        String url = "/api/requests/" + done.requestId() + "/review";

        call(post(url), done.user().token(), "{\"rating\": 0}")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.details.rating").value("Điểm đánh giá từ 1 đến 5 sao"));
        call(post(url), done.user().token(), "{\"rating\": 6}")
                .andExpect(status().isBadRequest());
        call(post(url), done.user().token(), "{\"rating\": 5, \"comment\": \"%s\"}".formatted("a".repeat(501)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.details.comment").value("Bình luận tối đa 500 ký tự"));
        call(post(url), done.user().token(), "{\"rating\": 5, \"comment\": \"%s\"}".formatted("a".repeat(500)))
                .andExpect(status().isCreated());
    }

    @Test
    void otherUsersRequest_returns404() throws Exception {
        Done done = completedRequest("0911111111");
        UserFixture other = user("0911111112");

        call(post("/api/requests/" + done.requestId() + "/review"), other.token(), "{\"rating\": 1}")
                .andExpect(status().isNotFound());
    }

    @Test
    void companyRatingAverage_updatesOnCreate_hide_unhide() throws Exception {
        long r5 = review(completedRequest("0911111111"), 5, "Rất tốt");
        review(completedRequest("0911111112"), 4, null);
        long r1 = review(completedRequest("0911111113"), 1, "Quảng cáo: mua phụ tùng giá rẻ liên hệ ...");

        assertThat(reloadCompany().getRatingAvg()).isCloseTo(10 / 3.0, org.assertj.core.data.Offset.offset(1e-9));
        assertThat(reloadCompany().getRatingCount()).isEqualTo(3);

        call(post("/api/admin/reviews/" + r1 + "/hide"), adminToken, null)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.hidden").value(true))
                .andExpect(jsonPath("$.companyName").value(company.company().getName()));
        assertThat(reloadCompany().getRatingAvg()).isEqualTo(4.5);
        assertThat(reloadCompany().getRatingCount()).isEqualTo(2);

        call(post("/api/admin/reviews/" + r1 + "/unhide"), adminToken, null).andExpect(status().isOk());
        assertThat(reloadCompany().getRatingCount()).isEqualTo(3);

        call(post("/api/admin/reviews/" + r5 + "/hide"), adminToken, null).andExpect(status().isOk());
        call(post("/api/admin/reviews/" + r1 + "/hide"), adminToken, null).andExpect(status().isOk());
        assertThat(reloadCompany().getRatingAvg()).isEqualTo(4.0);
        assertThat(reloadCompany().getRatingCount()).isEqualTo(1);
    }

    @Test
    void adminList_filtersByHidden_newestFirst() throws Exception {
        long first = review(completedRequest("0911111111"), 5, "Tốt");
        long second = review(completedRequest("0911111112"), 2, "Chậm");
        call(post("/api/admin/reviews/" + first + "/hide"), adminToken, null).andExpect(status().isOk());

        call(get("/api/admin/reviews"), adminToken, null)
                .andExpect(jsonPath("$.length()").value(2))
                .andExpect(jsonPath("$[0].id").value(second))
                .andExpect(jsonPath("$[0].userName").value("Người dùng thử"));
        call(get("/api/admin/reviews").param("hidden", "true"), adminToken, null)
                .andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].id").value(first));
        call(get("/api/admin/reviews").param("hidden", "false"), adminToken, null)
                .andExpect(jsonPath("$.length()").value(1));
    }

    @Test
    void reviewAppearsInRequestDetail_andCanReviewTurnsFalse() throws Exception {
        Done done = completedRequest("0911111111");
        review(done, 5, "Đến nhanh");

        call(get("/api/requests/" + done.requestId()), done.user().token(), null)
                .andExpect(jsonPath("$.review.rating").value(5))
                .andExpect(jsonPath("$.review.comment").value("Đến nhanh"))
                .andExpect(jsonPath("$.canReview").value(false));
    }

    @Test
    void nonAdmin_cannotModerate() throws Exception {
        Done done = completedRequest("0911111111");
        long id = review(done, 5, null);

        call(post("/api/admin/reviews/" + id + "/hide"), done.user().token(), null)
                .andExpect(status().isForbidden());
        call(post("/api/admin/reviews/999999/hide"), adminToken, null)
                .andExpect(status().isNotFound());
    }
}
