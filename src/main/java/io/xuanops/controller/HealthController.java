package io.xuanops.controller;

import io.milvus.client.MilvusServiceClient;
import io.milvus.grpc.ShowCollectionsResponse;
import io.milvus.param.R;
import io.milvus.param.collection.ShowCollectionsParam;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.time.Instant;
import java.util.Map;

@RestController
@RequestMapping("/health")
public class HealthController {

    private final String model;
    private final boolean ragEnabled;
    private final boolean milvusEnabled;
    private final ObjectProvider<MilvusServiceClient> milvusClientProvider;

    public HealthController(
            @Value("${rag.model}") String model,
            @Value("${rag.enabled}") boolean ragEnabled,
            @Value("${milvus.enabled}") boolean milvusEnabled,
            ObjectProvider<MilvusServiceClient> milvusClientProvider) {
        this.model = model;
        this.ragEnabled = ragEnabled;
        this.milvusEnabled = milvusEnabled;
        this.milvusClientProvider = milvusClientProvider;
    }

    @GetMapping("/live")
    public Map<String, Object> live() {
        return Map.of(
                "status", "UP",
                "timestamp", Instant.now().toString());
    }

    @GetMapping("/ready")
    public ResponseEntity<Map<String, Object>> ready() {
        if (!ragEnabled) {
            return ResponseEntity.ok(status("UP", "disabled"));
        }

        MilvusServiceClient client = milvusClientProvider.getIfAvailable();
        if (!milvusEnabled || client == null) {
            return ResponseEntity.status(503).body(status("DOWN", "unavailable"));
        }

        try {
            R<ShowCollectionsResponse> response = client.showCollections(
                    ShowCollectionsParam.newBuilder().build());
            if (response.getStatus() != 0) {
                return ResponseEntity.status(503).body(status("DOWN", "query_failed"));
            }
            return ResponseEntity.ok(status("UP", "connected"));
        } catch (RuntimeException exception) {
            return ResponseEntity.status(503).body(status("DOWN", "query_failed"));
        }
    }

    private Map<String, Object> status(String status, String milvusStatus) {
        return Map.of(
                "status", status,
                "modelProvider", "DashScope",
                "model", model,
                "ragEnabled", ragEnabled,
                "milvus", milvusStatus);
    }
}
