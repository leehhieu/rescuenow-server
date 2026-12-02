package com.example.rescueserver.matching;

import org.springframework.boot.context.properties.ConfigurationProperties;

/** Cấu hình ghép nối ({@code app.matching.*}): số công ty gợi ý tối đa. */
@ConfigurationProperties("app.matching")
public record MatchingProperties(Integer topN) {

    public MatchingProperties {
        topN = topN == null ? 5 : topN;
    }
}
