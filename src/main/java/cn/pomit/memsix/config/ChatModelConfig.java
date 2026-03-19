package cn.pomit.memsix.config;

import lombok.Data;
import org.apache.commons.lang3.StringUtils;

import java.util.Map;

@Data
public class ChatModelConfig {
    private String baseUrl;
    private String endpointPath = "/v1/chat/completions";
    private String apiKey;
    private Map<String, String> additionalHeaders;
    private Double temperature = 0.7;
    private String modelName;
    public static Builder builder(){
        return new Builder();
    }
    public static class Builder {
        private String baseUrl;
        private String endpointPath = "/v1/chat/completions";
        private String apiKey;
        private Map<String, String> additionalHeaders;
        private Double temperature = 0.7;
        private String modelName;

        public Builder baseUrl(String llmUrl) {
            this.baseUrl = llmUrl;
            return this;
        }

        public Builder endpointPath(String endpointPath) {
            this.endpointPath = endpointPath;
            return this;
        }

        public Builder apiKey(String llmApiKey) {
            this.apiKey = llmApiKey;
            return this;
        }

        public Builder additionalHeaders(Map<String, String> additionalHeaders) {
            this.additionalHeaders = additionalHeaders;
            return this;
        }

        public Builder temperature(Double temperature) {
            this.temperature = temperature;
            return this;
        }

        public Builder modelName(String modelName) {
            this.modelName = modelName;
            return this;
        }

        public ChatModelConfig build() {
            ChatModelConfig chatModelConfig = new ChatModelConfig();
            chatModelConfig.setBaseUrl(this.baseUrl);
            chatModelConfig.setApiKey(this.apiKey);
            chatModelConfig.setEndpointPath(this.endpointPath);
            chatModelConfig.setAdditionalHeaders(this.additionalHeaders);
            chatModelConfig.setTemperature(this.temperature);
            chatModelConfig.setModelName(this.modelName);
            return chatModelConfig;
        }
    }
}
