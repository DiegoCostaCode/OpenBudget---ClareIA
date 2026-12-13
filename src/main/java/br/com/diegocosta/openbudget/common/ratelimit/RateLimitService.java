package br.com.diegocosta.openbudget.common.ratelimit;

import com.github.benmanes.caffeine.cache.Cache;
import com.github.benmanes.caffeine.cache.Caffeine;
import io.github.bucket4j.Bandwidth;
import io.github.bucket4j.Bucket;
import io.github.bucket4j.ConsumptionProbe;
import org.springframework.stereotype.Service;

import java.time.Duration;

@Service
public class RateLimitService {

    private final RateLimitProperties properties;
    private final Cache<String, Bucket> buckets;

    public RateLimitService(RateLimitProperties properties) {
        this.properties = properties;
        this.buckets = Caffeine.newBuilder()
                .expireAfterAccess(Duration.ofHours(2))
                .maximumSize(100_000)
                .build();
    }

    public ConsumptionProbe tryConsume(RateLimitTier tier, String clientKey) {
        String cacheKey = tier.name() + ":" + clientKey;
        Bucket bucket = buckets.get(cacheKey, key -> createBucket(resolveRule(tier)));
        return bucket.tryConsumeAndReturnRemaining(1);
    }

    private RateLimitProperties.Rule resolveRule(RateLimitTier tier) {
        return switch (tier) {
            case SIGNUP -> properties.getSignup();
            case LOGIN -> properties.getLogin();
            case TOKEN_REFRESH -> properties.getTokenRefresh();
            case PASSWORD_RESET -> properties.getPasswordReset();
            case PASSWORD_RESET_VERIFY -> properties.getPasswordResetVerify();
            case EMAIL_VERIFICATION_SEND -> properties.getEmailVerificationSend();
            case EMAIL_VERIFICATION_VERIFY -> properties.getEmailVerificationVerify();
            case DEFAULT_API -> properties.getDefaultApi();
        };
    }

    private Bucket createBucket(RateLimitProperties.Rule rule) {
        long capacity = Math.max(1L, rule.getMaxRequests());
        long windowSeconds = Math.max(1L, rule.getWindowSeconds());

        Bandwidth limit = Bandwidth.builder()
                .capacity(capacity)
                .refillGreedy(capacity, Duration.ofSeconds(windowSeconds))
                .build();

        return Bucket.builder()
                .addLimit(limit)
                .build();
    }
}
