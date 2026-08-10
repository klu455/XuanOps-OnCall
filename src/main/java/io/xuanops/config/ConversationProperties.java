package io.xuanops.config;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.context.annotation.Configuration;

import java.time.Duration;

@Configuration
@ConfigurationProperties(prefix = "conversation")
public class ConversationProperties {

    private int maxWindowPairs = 6;
    private int maxSessions = 1_000;
    private Duration idleTtl = Duration.ofMinutes(30);

    public int getMaxWindowPairs() {
        return maxWindowPairs;
    }

    public void setMaxWindowPairs(int maxWindowPairs) {
        this.maxWindowPairs = maxWindowPairs;
    }

    public int getMaxSessions() {
        return maxSessions;
    }

    public void setMaxSessions(int maxSessions) {
        this.maxSessions = maxSessions;
    }

    public Duration getIdleTtl() {
        return idleTtl;
    }

    public void setIdleTtl(Duration idleTtl) {
        this.idleTtl = idleTtl;
    }
}
