package br.com.diegocosta.openbudget.common.ratelimit;

public enum RateLimitTier {
    SIGNUP,
    LOGIN,
    TOKEN_REFRESH,
    PASSWORD_RESET,
    PASSWORD_RESET_VERIFY,
    EMAIL_VERIFICATION_SEND,
    EMAIL_VERIFICATION_VERIFY,
    DEFAULT_API
}
