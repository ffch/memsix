package cn.pomit.memsix.memory;

import com.alibaba.fastjson2.JSONObject;
import cn.pomit.memsix.config.MemSixConfig;
import io.agentscope.core.model.transport.*;
import lombok.extern.slf4j.Slf4j;

import java.io.IOException;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

@Slf4j
public abstract class AbstractMemLongTermMemory implements MemSixLongTermMemory {
    private MemSixConfig memSixConfig;
    public static String SUMMARY_TAG = "summary";

    public AbstractMemLongTermMemory(MemSixConfig memSixConfig) {
        this.memSixConfig = memSixConfig;
    }

    public List<Float> getEmbedding(String text) throws IOException {
        HttpTransport transport = HttpTransportFactory.getDefault();
        JSONObject requestBody = new JSONObject();
        requestBody.put("input", List.of(text));
        requestBody.put("model", memSixConfig.getEmbedModelConfig().getModelName());
        Map<String, String> headers = new HashMap<>();
        headers.put("Authorization", "Bearer " + memSixConfig.getEmbedModelConfig().getApiKey());
        if (memSixConfig.getEmbedModelConfig().getAdditionalHeaders() != null){
            headers.putAll(memSixConfig.getEmbedModelConfig().getAdditionalHeaders());
        }
        String embedUrl = memSixConfig.getEmbedModelConfig().getBaseUrl();
        if (embedUrl.endsWith("/")) {
            embedUrl = embedUrl.substring(0, embedUrl.length() - 1);
        }
        if (!memSixConfig.getEmbedModelConfig().getEndpointPath().startsWith("/")) {
            embedUrl += "/";
        }
        embedUrl += memSixConfig.getEmbedModelConfig().getEndpointPath();
        HttpRequest request =
                HttpRequest.builder()
                        .url(embedUrl)
                        .method("POST")
                        .headers(headers)
                        .body(requestBody.toString())
                        .build();

        try {
            HttpResponse response = transport.execute(request);
            if (response.getStatusCode() != 200) {
                log.error("Failed to get embedding, status code: {}, response body: {}", response.getStatusCode(), response.getBody());
                return null;
            }
            JSONObject jsonResponse = JSONObject.parseObject(response.getBody());
            return jsonResponse.getJSONArray("data").getJSONObject(0).getJSONArray("embedding").toJavaList(Float.class);
        } catch (HttpTransportException e) {
            log.error("Error executing HTTP request", e);
            return null;
        }
    }

    // 3. 计算两个向量的余弦相似度
    public static double cosineSimilarity(List<Float> vecA, List<Float> vecB) {
        if (vecA == null || vecB == null || vecA.size() != vecB.size()) {
            return 0.0;
        }

        double dotProduct = 0.0;
        double normA = 0.0;
        double normB = 0.0;
        for (int i = 0; i < vecA.size(); i++) {
            dotProduct += vecA.get(i) * vecB.get(i);
            normA += vecA.get(i) * vecA.get(i);
            normB += vecB.get(i) * vecB.get(i);
        }

        if (normA == 0.0 || normB == 0.0) {
            return 0.0;
        }

        return dotProduct / (Math.sqrt(normA) * Math.sqrt(normB));
    }

}
