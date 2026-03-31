package cn.pomit.memsix.config;

import cn.pomit.memsix.enums.LanguageTag;
import cn.pomit.memsix.enums.StoreMode;
import lombok.Data;

import java.util.List;

@Data
public class MemSixElasticsearchConfig extends MemSixConfig{
    private String indexName = "agent_vector_index";
    protected List<String> hosts;
    protected String username;
    protected String password;
    protected String token;
    protected String apiKey;
    public static Builder builder(){
        return new Builder();
    }

    public static class Builder extends MemSixConfig.Builder {
        private String indexName = "agent_vector_index";
        protected List<String> hosts;
        protected String username;
        protected String password;
        protected String token;
        protected String apiKey;

        public Builder storeMode(StoreMode storeMode) {
            this.storeMode = storeMode;
            return this;
        }

        public Builder chatModelConfig(ChatModelConfig chatModelConfig) {
            this.chatModelConfig = chatModelConfig;
            return this;
        }

        public Builder embedModelConfig(EmbedModelConfig embedModelConfig) {
            this.embedModelConfig = embedModelConfig;
            return this;
        }

        public Builder indexName(String indexName) {
            this.indexName = indexName;
            return this;
        }

        public Builder languageTag(LanguageTag languageTag) {
            this.languageTag = languageTag;
            return this;
        }

        public Builder workspaceId(String workspaceId) {
            this.workspaceId = workspaceId;
            return this;
        }

        public Builder hosts(List<String> hosts) {
            this.hosts = hosts;
            return this;
        }

        public Builder username(String username) {
            this.username = username;
            return this;
        }

        public Builder password(String password) {
            this.password = password;
            return this;
        }

        public Builder token(String token) {
            this.token = token;
            return this;
        }

        public Builder apiKey(String apiKey) {
            this.apiKey = apiKey;
            return this;
        }

        public Builder addHost(String host) {
            if (this.hosts == null) {
                this.hosts = new java.util.ArrayList<>();
            }
            this.hosts.add(host);
            return this;
        }

        public MemSixElasticsearchConfig build() {
            MemSixElasticsearchConfig config = new MemSixElasticsearchConfig();
            config.setStoreMode(this.storeMode);
            config.setChatModelConfig(this.chatModelConfig);
            config.setEmbedModelConfig(this.embedModelConfig);
            config.setIndexName(this.indexName);
            config.setLanguageTag(this.languageTag);
            config.setEnableVectorSearch(true);
            config.setWorkspaceId(this.workspaceId);
            config.setHosts(this.hosts);
            config.setUsername(this.username);
            config.setPassword(this.password);
            config.setToken(this.token);
            config.setApiKey(this.apiKey);
            if (config.getEmbedModelConfig() == null){
                throw new IllegalArgumentException("embedding配置不能为空！");
            }
            return config;
        }
    }
}
