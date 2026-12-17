package com.afperdomo.bodegatech.module.auth;

import com.afperdomo.bodegatech.common.exception.AccountLockedException;
import com.afperdomo.bodegatech.module.auth.service.LoginThrottleService;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class LoginThrottleServiceTest {

    private static final String EMAIL = "ana@example.com";

    @Test
    void allowsAttemptsUntilTheMaximumFailures() {
        LoginThrottleService service = new LoginThrottleService(2, 15);

        assertThatCode(() -> service.assertAllowed(EMAIL)).doesNotThrowAnyException();
        service.recordFailure(EMAIL);

        assertThatCode(() -> service.assertAllowed(EMAIL)).doesNotThrowAnyException();
        service.recordFailure(EMAIL);

        assertThatThrownBy(() -> service.assertAllowed(EMAIL))
                .isInstanceOfSatisfying(AccountLockedException.class, ex ->
                        assertThat(ex.getRetryAfterSeconds()).isGreaterThanOrEqualTo(1));
    }

    @Test
    void successClearsAccumulatedFailures() {
        LoginThrottleService service = new LoginThrottleService(2, 15);
        service.recordFailure(EMAIL);
        service.recordFailure(EMAIL);

        service.recordSuccess(EMAIL);

        assertThatCode(() -> service.assertAllowed(EMAIL)).doesNotThrowAnyException();
    }

    @Test
    void failuresAreCountedPerEmail() {
        LoginThrottleService service = new LoginThrottleService(1, 15);
        service.recordFailure(EMAIL);

        assertThatThrownBy(() -> service.assertAllowed(EMAIL))
                .isInstanceOf(AccountLockedException.class);
        assertThatCode(() -> service.assertAllowed("otra@example.com"))
                .doesNotThrowAnyException();
    }

    @Test
    void ignoresFailuresRecordedWhenAlreadyLocked() {
        LoginThrottleService service = new LoginThrottleService(1, 15);
        service.recordFailure(EMAIL);

        assertThatCode(() -> service.recordFailure(EMAIL)).doesNotThrowAnyException();
    }

    @Test
    void rejectsInvalidConfiguration() {
        assertThatThrownBy(() -> new LoginThrottleService(0, 15))
                .isInstanceOf(IllegalStateException.class);
        assertThatThrownBy(() -> new LoginThrottleService(5, 0))
                .isInstanceOf(IllegalStateException.class);
    }
}
