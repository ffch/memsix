package cn.pomit.memsix.config;

import cn.pomit.memsix.enums.LanguageTag;
import cn.pomit.memsix.enums.StoreMode;
import cn.pomit.memsix.template.SqlTemplate;
import lombok.Data;
import org.springframework.jdbc.core.JdbcTemplate;

@Data
public class MemSixMysqlConfig extends MemSixConfig{
    private JdbcTemplate jdbcTemplate;
    private String summaryTableName = "agent_user_memory";
    private String dailyTableName = "agent_user_memory";

    private String summarySqlTemplate = SqlTemplate.RETRIEVE_MEMORY_SQL;
    private boolean useOneTableMode = true;

    private String dailySqlTemplate = SqlTemplate.RETRIEVE_DAILY_MEMORY_SQL;

    private String summaryVectorSqlTemplate = SqlTemplate.RETRIEVE_MEMORY_VECTOR_SQL;
    private String dailyVectorSqlTemplate = SqlTemplate.RETRIEVE_DAILY_MEMORY_VECTOR_SQL;


    public static Builder builder(){
        return new Builder();
    }

    public static class Builder extends MemSixConfig.Builder {
        private JdbcTemplate jdbcTemplate;
        private String summaryTableName = "agent_user_memory";
        private String dailyTableName = "agent_user_daily_memory";

        private String summarySqlTemplate = SqlTemplate.RETRIEVE_MEMORY_SQL;
        private boolean useOneTableMode = true;

        private String dailySqlTemplate = SqlTemplate.RETRIEVE_DAILY_MEMORY_SQL;

        private String summaryVectorSqlTemplate = SqlTemplate.RETRIEVE_MEMORY_VECTOR_SQL;

        private String dailyVectorSqlTemplate = SqlTemplate.RETRIEVE_DAILY_MEMORY_VECTOR_SQL;

        public Builder storeMode(StoreMode storeMode) {
            this.storeMode = storeMode;
            return this;
        }

        public Builder jdbcTemplate(JdbcTemplate jdbcTemplate) {
            this.jdbcTemplate = jdbcTemplate;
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

        public Builder enableVectorSearch(boolean enableVectorSearch) {
            this.enableVectorSearch = enableVectorSearch;
            return this;
        }

        public Builder workspaceId(String workspaceId) {
            this.workspaceId = workspaceId;
            return this;
        }

        public Builder languageTag(LanguageTag languageTag) {
            this.languageTag = languageTag;
            return this;
        }

        public Builder summaryTableName(String summaryTableName) {
            this.summaryTableName = summaryTableName;
            return this;
        }

        public Builder dailyTableName(String dailyTableName) {
            this.dailyTableName = dailyTableName;
            return this;
        }

        public Builder summarySqlTemplate(String summarySqlTemplate) {
            this.summarySqlTemplate = summarySqlTemplate;
            return this;
        }

        public Builder dailySqlTemplate(String dailySqlTemplate) {
            this.dailySqlTemplate = dailySqlTemplate;
            return this;
        }

        public Builder useOneTableMode(boolean useOneTableMode) {
            this.useOneTableMode = useOneTableMode;
            return this;
        }

        public Builder summaryVectorSqlTemplate(String summaryVectorSqlTemplate) {
            this.summaryVectorSqlTemplate = summaryVectorSqlTemplate;
            return this;
        }

        public Builder dailyVectorSqlTemplate(String dailyVectorSqlTemplate) {
            this.dailyVectorSqlTemplate = dailyVectorSqlTemplate;
            return this;
        }

        public MemSixMysqlConfig build() {
            MemSixMysqlConfig config = new MemSixMysqlConfig();
            config.setStoreMode(storeMode);
            config.setJdbcTemplate(jdbcTemplate);
            config.setChatModelConfig(chatModelConfig);
            config.setEmbedModelConfig(embedModelConfig);
            config.setEnableVectorSearch(enableVectorSearch);
            config.setWorkspaceId(workspaceId);
            config.setLanguageTag(languageTag);
            config.setSummaryTableName(summaryTableName);
            config.setDailyTableName(dailyTableName);
            config.setSummarySqlTemplate(summarySqlTemplate);
            config.setDailySqlTemplate(dailySqlTemplate);
            config.setUseOneTableMode(useOneTableMode);
            config.setSummaryVectorSqlTemplate(summaryVectorSqlTemplate);
            config.setDailyVectorSqlTemplate(dailyVectorSqlTemplate);
            return config;
        }
    }
}
