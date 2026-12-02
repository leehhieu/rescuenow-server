package com.example.rescueserver.location;

import static org.hamcrest.Matchers.hasSize;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.example.rescueserver.IntegrationTestBase;

import org.junit.jupiter.api.Test;

class LocationControllerTest extends IntegrationTestBase {

    @Test
    void list_withoutToken_returnsTenPresetLocations() throws Exception {
        mvc.perform(get("/api/locations"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(10)))
                .andExpect(jsonPath("$[1].id").value("BACH_KHOA"))
                .andExpect(jsonPath("$[1].name").value("ĐH Bách khoa Hà Nội, Q. Hai Bà Trưng"))
                .andExpect(jsonPath("$[1].lat").value(21.0050))
                .andExpect(jsonPath("$[1].lng").value(105.8430))
                .andExpect(jsonPath("$[9].id").value("NOI_BAI"));
    }
}
