package cn.pomit.memsix.config;

import lombok.Data;

import java.util.Map;

@Data
public class EmbedModelConfig {
    private String embeddingsUrl;
    private String embeddingsApiKey;
    private Map<String, String> additionalHeaders;
    private String embeddingsModelName;

    public static EmbedModelConfig.Builder builder(){
        return new EmbedModelConfig.Builder();
    }
    public static class Builder {
        private String embeddingsUrl;
        private String embeddingsApiKey;
        private Map<String, String> additionalHeaders;
        private String embeddingsModelName;

        public Builder embeddingsUrl(String embeddingsUrl) {
            this.embeddingsUrl = embeddingsUrl;
            return this;
        }

        public Builder embeddingsApiKey(String embeddingsApiKey) {
            this.embeddingsApiKey = embeddingsApiKey;
            return this;
        }

        public Builder additionalHeaders(Map<String, String> additionalHeaders) {
            this.additionalHeaders = additionalHeaders;
            return this;
        }

        public Builder embeddingsModelName(String embeddingsModelName) {
            this.embeddingsModelName = embeddingsModelName;
            return this;
        }

        public EmbedModelConfig build() {
            EmbedModelConfig embedModelConfig = new EmbedModelConfig();
            embedModelConfig.setEmbeddingsUrl(this.embeddingsUrl);
            embedModelConfig.setEmbeddingsApiKey(this.embeddingsApiKey);
            embedModelConfig.setAdditionalHeaders(this.additionalHeaders);
            embedModelConfig.setEmbeddingsModelName(this.embeddingsModelName);
            return embedModelConfig;
        }
    }
}
