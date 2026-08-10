package io.xuanops.config;

import io.xuanops.agent.tool.DateTimeTools;
import io.xuanops.agent.tool.InternalDocsTools;
import io.xuanops.agent.tool.QueryMetricsTools;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.ai.tool.ToolCallbackProvider;
import org.springframework.ai.tool.method.MethodToolCallbackProvider;

import java.util.ArrayList;
import java.util.List;

/**
 * 注册项目内已经接入真实数据源的工具。MCP 工具由 Spring AI 额外提供，
 * ChatService 会合并并按工具名去重。
 */
@Configuration
public class ToolProviderConfig {

    @Bean
    public ToolCallbackProvider localToolCallbackProvider(
            DateTimeTools dateTimeTools,
            ObjectProvider<InternalDocsTools> internalDocsToolsProvider,
            ObjectProvider<QueryMetricsTools> queryMetricsToolsProvider) {
        List<Object> toolObjects = new ArrayList<>();
        toolObjects.add(dateTimeTools);
        internalDocsToolsProvider.ifAvailable(toolObjects::add);
        queryMetricsToolsProvider.ifAvailable(toolObjects::add);
        return MethodToolCallbackProvider.builder()
                .toolObjects(toolObjects.toArray())
                .build();
    }
}
