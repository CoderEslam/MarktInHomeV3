package com.doubleclick.marktinhome.auth;

import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

/** Which ResetCodeSender each profile gets: the code is only ever logged in dev and test. */
class ResetCodeSenderProfileTest {

    private final ApplicationContextRunner runner = new ApplicationContextRunner()
            .withUserConfiguration(LoggingResetCodeSender.class, ResetCodeSenderConfig.class);

    @Test
    void devAndTestLogTheCode() {
        for (String profile : List.of("dev", "test")) {
            runner.withPropertyValues("spring.profiles.active=" + profile).run(context -> {
                assertThat(context).hasNotFailed();
                assertThat(context.getBean(ResetCodeSender.class)).isInstanceOf(LoggingResetCodeSender.class);
            });
        }
    }

    @Test
    void anyOtherProfileRefusesToStart() {
        runner.withPropertyValues("spring.profiles.active=prod").run(context -> {
            assertThat(context).hasFailed();
            assertThat(context.getStartupFailure())
                    .rootCause().hasMessage("No reset-code sender is configured for this profile.");
        });
    }

    @Test
    void noProfileRefusesToStartToo() {
        runner.run(context -> {
            assertThat(context).hasFailed();
            assertThat(context.getStartupFailure())
                    .rootCause().hasMessage("No reset-code sender is configured for this profile.");
        });
    }
}
