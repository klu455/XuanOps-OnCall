package io.xuanops;

import io.xuanops.service.ChatService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;

import java.util.Arrays;

import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest
@org.springframework.test.context.ActiveProfiles("test")
class XuanOpsApplicationTest {

    @Autowired
    private ChatService chatService;

    @Test
    void contextLoadsForAutomatedTests() {
    }

    @Test
    void agentToolsHaveUniqueNames() {
        var names = Arrays.stream(chatService.getToolCallbacks())
                .map(callback -> callback.getToolDefinition().name())
                .toList();

        assertThat(names).doesNotHaveDuplicates();
        assertThat(names).contains("getCurrentDateTime");
    }
}
