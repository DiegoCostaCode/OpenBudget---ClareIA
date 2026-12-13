package br.com.diegocosta.openbudget.common.ratelimit;

import lombok.Getter;
import lombok.Setter;
import org.springframework.boot.context.properties.ConfigurationProperties;

@Getter
@Setter
@ConfigurationProperties(prefix = "app.security.rate-limit")
public class RateLimitProperties {

    private boolean enabled = true;
    private Rule signup = new Rule(5, 3600);
    private Rule login = new Rule(20, 900);
    private Rule tokenRefresh = new Rule(30, 900);
    private Rule passwordReset = new Rule(5, 900);
    private Rule passwordResetVerify = new Rule(10, 900);
    private Rule emailVerificationSend = new Rule(5, 900);
    private Rule emailVerificationVerify = new Rule(10, 900);
    private Rule defaultApi = new Rule(120, 60);

    @Getter
    @Setter
    public static class Rule {
        private long maxRequests;
        private long windowSeconds;

        public Rule() {
        }

        public Rule(long maxRequests, long windowSeconds) {
            this.maxRequests = maxRequests;
            this.windowSeconds = windowSeconds;
        }
    }
}
