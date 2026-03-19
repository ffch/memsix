package cn.pomit.memsix.config;

import lombok.Data;

import java.util.Map;

@Data
public class ChatModelConfig {
    private String llmUrl;
    private String llmApiKey;
    private Map<String, String> additionalHeaders;
    private Double temperature = 0.7;
    private String modelName;
    public static Builder builder(){
        return new Builder();
    }
    public static class Builder {
        private String llmUrl;
        private String llmApiKey;
        private Map<String, String> additionalHeaders;
        private Double temperature = 0.7;
        private String modelName;

        public Builder llmUrl(String llmUrl) {
            this.llmUrl = llmUrl;
            return this;
        }

        public Builder llmApiKey(String llmApiKey) {
            this.llmApiKey = llmApiKey;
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
            chatModelConfig.setLlmUrl(this.llmUrl);
            chatModelConfig.setLlmApiKey(this.llmApiKey);
            chatModelConfig.setAdditionalHeaders(this.additionalHeaders);
            chatModelConfig.setTemperature(this.temperature);
            chatModelConfig.setModelName(this.modelName);
            return chatModelConfig;
        }
    }
}
