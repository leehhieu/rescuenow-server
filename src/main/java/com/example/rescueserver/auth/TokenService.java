package com.example.rescueserver.auth;

import java.time.Clock;
import java.time.Instant;

import com.example.rescueserver.common.config.JwtProperties;
import com.example.rescueserver.user.User;

import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.JwsHeader;
import org.springframework.security.oauth2.jwt.JwtClaimsSet;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.JwtEncoderParameters;
import org.springframework.stereotype.Service;

/** Phát hành JWT: claim {@code sub} = userId, {@code role}, {@code companyId} (nếu có), hạn {@code app.jwt.ttl}. */
@Service
public class TokenService {

    public static final String CLAIM_ROLE = "role";
    public static final String CLAIM_COMPANY_ID = "companyId";

    private final JwtEncoder encoder;
    private final JwtProperties properties;
    private final Clock clock;

    public TokenService(JwtEncoder encoder, JwtProperties properties, Clock clock) {
        this.encoder = encoder;
        this.properties = properties;
        this.clock = clock;
    }

    public IssuedToken issue(User user) {
        Instant now = clock.instant();
        Instant expiresAt = now.plus(properties.ttl());
        JwtClaimsSet.Builder claims = JwtClaimsSet.builder()
                .subject(String.valueOf(user.getId()))
                .claim(CLAIM_ROLE, user.getRole().name())
                .issuedAt(now)
                .expiresAt(expiresAt);
        if (user.getCompany() != null) {
            claims.claim(CLAIM_COMPANY_ID, user.getCompany().getId());
        }
        JwsHeader header = JwsHeader.with(MacAlgorithm.HS256).build();
        String token = encoder.encode(JwtEncoderParameters.from(header, claims.build())).getTokenValue();
        return new IssuedToken(token, expiresAt);
    }

    public record IssuedToken(String token, Instant expiresAt) {
    }
}
