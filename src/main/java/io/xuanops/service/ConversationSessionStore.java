package io.xuanops.service;

import io.xuanops.config.ConversationProperties;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.beans.factory.annotation.Autowired;

import java.time.Clock;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentMap;
import java.util.concurrent.atomic.AtomicLong;

/**
 * 有容量上限和空闲过期策略的会话存储，避免原实现的会话数量无限增长。
 */
@Service
public class ConversationSessionStore {

    private final ConcurrentMap<String, SessionInfo> sessions = new ConcurrentHashMap<>();
    private final ConversationProperties properties;
    private final Clock clock;
    private final AtomicLong accessSequence = new AtomicLong();

    @Autowired
    public ConversationSessionStore(ConversationProperties properties) {
        this(properties, Clock.systemUTC());
    }

    ConversationSessionStore(ConversationProperties properties, Clock clock) {
        this.properties = properties;
        this.clock = clock;
    }

    public SessionInfo getOrCreate(String requestedId) {
        String sessionId = requestedId == null || requestedId.isBlank()
                ? UUID.randomUUID().toString()
                : requestedId.trim();
        long now = clock.millis();
        SessionInfo session = sessions.computeIfAbsent(
                sessionId,
                id -> new SessionInfo(
                        id,
                        now,
                        accessSequence.incrementAndGet(),
                        properties.getMaxWindowPairs()));
        session.touch(now, accessSequence.incrementAndGet());
        enforceCapacity(sessionId);
        return session;
    }

    public Optional<SessionInfo> find(String sessionId) {
        if (sessionId == null || sessionId.isBlank()) {
            return Optional.empty();
        }
        SessionInfo session = sessions.get(sessionId);
        if (session != null) {
            session.touch(clock.millis(), accessSequence.incrementAndGet());
        }
        return Optional.ofNullable(session);
    }

    public boolean clear(String sessionId) {
        SessionInfo session = sessions.get(sessionId);
        if (session == null) {
            return false;
        }
        session.clearHistory();
        session.touch(clock.millis(), accessSequence.incrementAndGet());
        return true;
    }

    public int size() {
        return sessions.size();
    }

    @Scheduled(fixedDelayString = "${conversation.cleanup-interval-ms:300000}")
    public int removeExpired() {
        long cutoff = clock.millis() - properties.getIdleTtl().toMillis();
        int before = sessions.size();
        sessions.entrySet().removeIf(entry -> entry.getValue().getLastAccessTime() < cutoff);
        return before - sessions.size();
    }

    private void enforceCapacity(String protectedSessionId) {
        int maximum = Math.max(1, properties.getMaxSessions());
        while (sessions.size() > maximum) {
            sessions.entrySet().stream()
                    .filter(entry -> !entry.getKey().equals(protectedSessionId))
                    .min(Map.Entry.comparingByValue(
                            java.util.Comparator.comparingLong(SessionInfo::getAccessOrder)))
                    .ifPresent(entry -> sessions.remove(entry.getKey(), entry.getValue()));
        }
    }

    public static final class SessionInfo {
        private final String sessionId;
        private final long createTime;
        private final int maxWindowPairs;
        private final Deque<Message> messages = new ArrayDeque<>();
        private final AtomicLong lastAccessTime;
        private final AtomicLong accessOrder;

        SessionInfo(String sessionId, long createTime, long accessOrder, int maxWindowPairs) {
            this.sessionId = sessionId;
            this.createTime = createTime;
            this.maxWindowPairs = Math.max(1, maxWindowPairs);
            this.lastAccessTime = new AtomicLong(createTime);
            this.accessOrder = new AtomicLong(accessOrder);
        }

        public synchronized void addMessage(String userQuestion, String aiAnswer) {
            messages.addLast(new Message("user", userQuestion));
            messages.addLast(new Message("assistant", aiAnswer));
            while (messages.size() > maxWindowPairs * 2) {
                messages.removeFirst();
                if (!messages.isEmpty()) {
                    messages.removeFirst();
                }
            }
        }

        public synchronized List<Map<String, String>> getHistory() {
            List<Map<String, String>> copy = new ArrayList<>(messages.size());
            for (Message message : messages) {
                Map<String, String> item = new LinkedHashMap<>();
                item.put("role", message.role());
                item.put("content", message.content());
                copy.add(item);
            }
            return copy;
        }

        public synchronized void clearHistory() {
            messages.clear();
        }

        public synchronized int getMessagePairCount() {
            return messages.size() / 2;
        }

        public String getSessionId() {
            return sessionId;
        }

        public long getCreateTime() {
            return createTime;
        }

        public long getLastAccessTime() {
            return lastAccessTime.get();
        }

        long getAccessOrder() {
            return accessOrder.get();
        }

        void touch(long timestamp, long order) {
            lastAccessTime.set(timestamp);
            accessOrder.set(order);
        }
    }

    private record Message(String role, String content) {
    }
}
