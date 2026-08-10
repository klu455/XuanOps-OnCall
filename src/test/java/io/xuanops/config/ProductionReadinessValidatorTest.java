package io.xuanops.config;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThatThrownBy;

class ProductionReadinessValidatorTest {

    @Test
    void rejectsMissingRealModelApiKey() {
        ProductionReadinessValidator validator = new ProductionReadinessValidator(
                "",
                false,
                false,
                false,
                "",
                false,
                "",
                "");

        assertThatThrownBy(validator::validate)
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("DASHSCOPE_API_KEY");
    }

    @Test
    void rejectsRagWithoutMilvus() {
        ProductionReadinessValidator validator = new ProductionReadinessValidator(
                "real-key-value",
                true,
                false,
                false,
                "",
                false,
                "",
                "");

        assertThatThrownBy(validator::validate)
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("MILVUS_ENABLED");
    }
}
