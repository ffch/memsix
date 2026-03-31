package cn.pomit.memsix.config;

import lombok.Data;

import java.util.Map;

@Data
public class EmbedModelConfig {
    private String baseUrl;
    private String endpointPath = "/v1/embeddings";
    private String apiKey;
    private Map<String, String> additionalHeaders;
    private String modelName;
    private Integer dimensions;

    public static EmbedModelConfig.Builder builder(){
        return new EmbedModelConfig.Builder();
    }
    public static class Builder {
        private String baseUrl;
        private String endpointPath = "/v1/embeddings";
        private String apiKey;
        private Map<String, String> additionalHeaders;
        private String modelName;

        private Integer dimensions;

        public Builder baseUrl(String baseUrl) {
            this.baseUrl = baseUrl;
            return this;
        }

        public Builder endpointPath(String endpointPath) {
            this.endpointPath = endpointPath;
            return this;
        }

        public Builder apiKey(String apiKey) {
            this.apiKey = apiKey;
            return this;
        }

        public Builder additionalHeaders(Map<String, String> additionalHeaders) {
            this.additionalHeaders = additionalHeaders;
            return this;
        }

        public Builder modelName(String modelName) {
            this.modelName = modelName;
            return this;
        }

        public Builder dimensions(int dimensions) {
            this.dimensions = dimensions;
            return this;
        }

        public EmbedModelConfig build() {
            EmbedModelConfig embedModelConfig = new EmbedModelConfig();
            embedModelConfig.setBaseUrl(this.baseUrl);
            embedModelConfig.setEndpointPath(this.endpointPath);
            embedModelConfig.setApiKey(this.apiKey);
            embedModelConfig.setAdditionalHeaders(this.additionalHeaders);
            embedModelConfig.setModelName(this.modelName);
            embedModelConfig.setDimensions(this.dimensions);
            return embedModelConfig;
        }
    }
}
