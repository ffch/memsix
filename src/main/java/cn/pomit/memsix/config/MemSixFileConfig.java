package cn.pomit.memsix.config;

import cn.pomit.memsix.enums.LanguageTag;
import cn.pomit.memsix.enums.StoreMode;
import lombok.Data;

@Data
public class MemSixFileConfig extends MemSixConfig{
    private String workDirectory;

    public static Builder builder(){
        return new Builder();
    }

    public static class Builder extends MemSixConfig.Builder {
        private String workDirectory = "./memsix_data";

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

        public Builder workDirectory(String workDirectory) {
            this.workDirectory = workDirectory;
            return this;
        }

        public Builder languageTag(LanguageTag languageTag) {
            this.languageTag = languageTag;
            return this;
        }

        public Builder enableVectorSearch(boolean enableVectorSearch) {
            this.enableVectorSearch = enableVectorSearch;
            return this;
        }

        public Builder workspaceId(String workspaceId) {
            this.workspaceId = workspaceId;
            return this;
        }

        public MemSixFileConfig build() {
            MemSixFileConfig config = new MemSixFileConfig();
            config.setStoreMode(this.storeMode);
            config.setChatModelConfig(this.chatModelConfig);
            config.setEmbedModelConfig(this.embedModelConfig);
            config.setWorkDirectory(this.workDirectory);
            config.setLanguageTag(this.languageTag);
            config.setEnableVectorSearch(this.enableVectorSearch);
            config.setWorkspaceId(this.workspaceId);
            return config;
        }
    }
}
