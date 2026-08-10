package io.xuanops.service;

import io.xuanops.config.ConversationProperties;
import org.junit.jupiter.api.Test;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneId;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;

import static org.assertj.core.api.Assertions.assertThat;

class ConversationSessionStoreTest {

    @Test
    void keepsOnlyTheConfiguredNumberOfMessagePairs() {
        ConversationProperties properties = properties(3, 10, Duration.ofMinutes(30));
        ConversationSessionStore store = new ConversationSessionStore(properties);
        ConversationSessionStore.SessionInfo session = store.getOrCreate("session");

        for (int index = 0; index < 8; index++) {
            session.addMessage("question-" + index, "answer-" + index);
        }

        List<Map<String, String>> history = session.getHistory();
        assertThat(session.getMessagePairCount()).isEqualTo(3);
        assertThat(history).hasSize(6);
        assertThat(history.get(0).get("content")).isEqualTo("question-5");
    }

    @Test
    void capsTotalSessionCardinality() {
        ConversationSessionStore store = new ConversationSessionStore(
                properties(3, 2, Duration.ofMinutes(30)));

        store.getOrCreate("oldest");
        store.getOrCreate("middle");
        store.getOrCreate("newest");

        assertThat(store.size()).isEqualTo(2);
        assertThat(store.find("oldest")).isEmpty();
        assertThat(store.find("newest")).isPresent();
    }

    @Test
    void removesIdleSessions() {
        MutableClock clock = new MutableClock(Instant.parse("2026-07-23T00:00:00Z"));
        ConversationSessionStore store = new ConversationSessionStore(
                properties(3, 10, Duration.ofMinutes(30)),
                clock);
        store.getOrCreate("expired");

        clock.advance(Duration.ofMinutes(31));
        int removed = store.removeExpired();

        assertThat(removed).isEqualTo(1);
        assertThat(store.size()).isZero();
    }

    @Test
    void concurrentWritesNeverCorruptPairBoundaries() throws Exception {
        ConversationSessionStore store = new ConversationSessionStore(
                properties(25, 10, Duration.ofMinutes(30)));
        ConversationSessionStore.SessionInfo session = store.getOrCreate("parallel");
        ExecutorService executor = Executors.newFixedThreadPool(8);

        for (int index = 0; index < 200; index++) {
            int task = index;
            executor.submit(() -> session.addMessage("q-" + task, "a-" + task));
        }
        executor.shutdown();
        assertThat(executor.awaitTermination(10, TimeUnit.SECONDS)).isTrue();

        assertThat(session.getMessagePairCount()).isEqualTo(25);
        assertThat(session.getHistory()).hasSize(50);
        for (int index = 0; index < session.getHistory().size(); index += 2) {
            assertThat(session.getHistory().get(index).get("role")).isEqualTo("user");
            assertThat(session.getHistory().get(index + 1).get("role")).isEqualTo("assistant");
        }
    }

    private ConversationProperties properties(
            int maxWindowPairs,
            int maxSessions,
            Duration idleTtl) {
        ConversationProperties properties = new ConversationProperties();
        properties.setMaxWindowPairs(maxWindowPairs);
        properties.setMaxSessions(maxSessions);
        properties.setIdleTtl(idleTtl);
        return properties;
    }

    private static final class MutableClock extends Clock {
        private Instant instant;

        private MutableClock(Instant instant) {
            this.instant = instant;
        }

        private void advance(Duration duration) {
            instant = instant.plus(duration);
        }

        @Override
        public ZoneId getZone() {
            return ZoneId.of("UTC");
        }

        @Override
        public Clock withZone(ZoneId zone) {
            return this;
        }

        @Override
        public Instant instant() {
            return instant;
        }
    }
}
