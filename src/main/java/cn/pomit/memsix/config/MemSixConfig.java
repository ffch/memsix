package cn.pomit.memsix.config;

import cn.pomit.memsix.enums.LanguageTag;
import cn.pomit.memsix.enums.StoreMode;
import lombok.Data;

@Data
public class MemSixConfig {
    protected StoreMode storeMode;

    protected ChatModelConfig chatModelConfig;

    protected EmbedModelConfig embedModelConfig;

    protected boolean enableVectorSearch = false;

    protected String workspaceId;


    protected LanguageTag languageTag = LanguageTag.ZH_CN;

    public static MemSixFileConfig.Builder fileMode() {
        return MemSixFileConfig.builder().storeMode(StoreMode.FILE);
    }

    public static MemSixMysqlConfig.Builder mysqlMode() {
        return MemSixMysqlConfig.builder().storeMode(StoreMode.MYSQL);
    }

    public static class Builder {
        protected StoreMode storeMode;

        protected ChatModelConfig chatModelConfig;

        protected boolean enableVectorSearch = false;

        protected String workspaceId;

        protected EmbedModelConfig embedModelConfig;

        protected LanguageTag languageTag = LanguageTag.ZH_CN;
    }
}
