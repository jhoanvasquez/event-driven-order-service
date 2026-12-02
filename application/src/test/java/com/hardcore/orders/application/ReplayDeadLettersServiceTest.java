package com.hardcore.orders.application;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.hardcore.orders.application.port.out.DeadLetterChannel;
import com.hardcore.orders.application.port.out.ReplayAudit;
import com.hardcore.orders.application.service.ReplayDeadLettersService;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;

class ReplayDeadLettersServiceTest {

    private static final Clock CLOCK =
            Clock.fixed(Instant.parse("2026-12-02T10:00:00Z"), ZoneOffset.UTC);

    private final List<String> audited = new ArrayList<>();
    private final ReplayAudit audit = (eventId, at) -> audited.add(eventId);

    private ReplayDeadLettersService serviceReplaying(String... ids) {
        DeadLetterChannel channel =
                new DeadLetterChannel() {
                    @Override
                    public long depth() {
                        return ids.length;
                    }

                    @Override
                    public List<String> replay(int maxMessages) {
                        return List.of(ids).subList(0, Math.min(maxMessages, ids.length));
                    }
                };
        return new ReplayDeadLettersService(channel, audit, CLOCK);
    }

    @Test
    void replays_and_audits_each_message() {
        int count = serviceReplaying("e-1", "e-2").replay(10);

        assertThat(count).isEqualTo(2);
        assertThat(audited).containsExactly("e-1", "e-2");
    }

    @Test
    void returns_zero_when_the_dlq_is_empty() {
        assertThat(serviceReplaying().replay(10)).isZero();
        assertThat(audited).isEmpty();
    }

    @Test
    void rejects_a_non_positive_limit() {
        assertThatThrownBy(() -> serviceReplaying("e-1").replay(0))
                .isInstanceOf(IllegalArgumentException.class);
    }
}
