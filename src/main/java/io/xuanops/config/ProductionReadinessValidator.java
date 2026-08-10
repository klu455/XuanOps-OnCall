package io.xuanops.config;

import jakarta.annotation.PostConstruct;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

/**
 * 阻止缺少真实外部服务配置的实例进入运行状态。
 */
@Component
@ConditionalOnProperty(
        name = "xuanops.ai.enabled",
        havingValue = "true",
        matchIfMissing = true)
public class ProductionReadinessValidator {

    private final String dashScopeApiKey;
    private final boolean ragEnabled;
    private final boolean milvusEnabled;
    private final boolean prometheusEnabled;
    private final String prometheusBaseUrl;
    private final boolean mcpEnabled;
    private final String mcpServerUrl;
    private final String mcpSseEndpoint;

    public ProductionReadinessValidator(
            @Value("${spring.ai.dashscope.api-key:}") String dashScopeApiKey,
            @Value("${rag.enabled:true}") boolean ragEnabled,
            @Value("${milvus.enabled:false}") boolean milvusEnabled,
            @Value("${prometheus.enabled:false}") boolean prometheusEnabled,
            @Value("${prometheus.base-url:}") String prometheusBaseUrl,
            @Value("${spring.ai.mcp.client.enabled:false}") boolean mcpEnabled,
            @Value("${MCP_SERVER_URL:}") String mcpServerUrl,
            @Value("${MCP_SSE_ENDPOINT:}") String mcpSseEndpoint) {
        this.dashScopeApiKey = dashScopeApiKey;
        this.ragEnabled = ragEnabled;
        this.milvusEnabled = milvusEnabled;
        this.prometheusEnabled = prometheusEnabled;
        this.prometheusBaseUrl = prometheusBaseUrl;
        this.mcpEnabled = mcpEnabled;
        this.mcpServerUrl = mcpServerUrl;
        this.mcpSseEndpoint = mcpSseEndpoint;
    }

    @PostConstruct
    void validate() {
        require(
                isConfigured(dashScopeApiKey),
                "DASHSCOPE_API_KEY 必须配置，生产服务不支持本地假模型或无模型降级");
        require(
                !ragEnabled || milvusEnabled,
                "RAG_ENABLED=true 时必须同时设置 MILVUS_ENABLED=true");
        require(
                !prometheusEnabled || isHttpUrl(prometheusBaseUrl),
                "PROMETHEUS_ENABLED=true 时必须配置有效的 PROMETHEUS_BASE_URL");
        require(
                !mcpEnabled || (isHttpUrl(mcpServerUrl) && isConfigured(mcpSseEndpoint)),
                "MCP_ENABLED=true 时必须配置真实的 MCP_SERVER_URL 和 MCP_SSE_ENDPOINT");
    }

    private static boolean isConfigured(String value) {
        return value != null
                && !value.isBlank()
                && !value.contains("your-")
                && !value.contains("replace-me");
    }

    private static boolean isHttpUrl(String value) {
        return isConfigured(value)
                && (value.startsWith("https://") || value.startsWith("http://"));
    }

    private static void require(boolean condition, String message) {
        if (!condition) {
            throw new IllegalStateException(message);
        }
    }
}
