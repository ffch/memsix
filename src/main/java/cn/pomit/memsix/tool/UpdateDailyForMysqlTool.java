package cn.pomit.memsix.tool;

import cn.pomit.memsix.memory.mysql.MysqlBasedMemLongTermMemory;
import cn.pomit.memsix.template.I18nTemplate;
import cn.pomit.memsix.template.SqlTemplate;
import cn.pomit.memsix.template.StTemplate;
import com.alibaba.fastjson2.JSON;
import io.agentscope.core.message.ToolResultBlock;
import io.agentscope.core.tool.AgentTool;
import io.agentscope.core.tool.ToolCallParam;
import lombok.extern.slf4j.Slf4j;
import reactor.core.publisher.Mono;

import java.io.IOException;
import java.util.List;
import java.util.Map;

@Slf4j
public class UpdateDailyForMysqlTool implements AgentTool {
    private MysqlBasedMemLongTermMemory memLongTermMemory;

    public UpdateDailyForMysqlTool(MysqlBasedMemLongTermMemory memLongTermMemory) {
        this.memLongTermMemory = memLongTermMemory;
    }
    @Override
    public String getName() {
        return I18nTemplate.getTemplate(memLongTermMemory.getMemSixMysqlConfig().getLanguageTag(), "writeDateFileToolName");
    }

    @Override
    public String getDescription() {
        return I18nTemplate.getTemplate(memLongTermMemory.getMemSixMysqlConfig().getLanguageTag(), "writeDateFileToolDesc");
    }

    @Override
    public Map<String, Object> getParameters() {
        String schema = """
                {
                    "type": "object",
                    "properties": {
                        "date": {
                            "type": "string",
                            "description": "更新的日期，格式为YYYY-MM-DD"
                        },
                        "markdown": {
                            "type": "string",
                            "description": "更新后的文件内容，markdown格式"
                        }
                    },
                    "required": [
                        "date",
                        "markdown"
                    ]
                }
                """;
        return JSON.parseObject(schema);
    }

    @Override
    public Mono<ToolResultBlock> callAsync(ToolCallParam param) {
        String markdown = (String) param.getInput().get("markdown");
        String date = (String) param.getInput().get("date");
        log.info("调用UpdateDailyForMysqlTool，日期参数: {}, markdown内容长度: {}", date, markdown != null ? markdown.length() : 0);
        try {
            if (markdown == null || markdown.isBlank()) {
                log.warn("Received empty markdown content for date: {}", date);
                return Mono.just(ToolResultBlock.text("Markdown content cannot be empty"));
            }
            log.info("Daily memory:{} updated successfully at {}", date, markdown);
            String embeddings = "";
            if (memLongTermMemory.getMemSixMysqlConfig().isEnableVectorSearch() && memLongTermMemory.getMemSixMysqlConfig().getEmbedModelConfig() != null) {
                List<Float> embeddingsArray = memLongTermMemory.getEmbedding(markdown);
                if (embeddingsArray != null) {
                    embeddings = JSON.toJSONString(embeddingsArray);
                }
            }
            // 更新后内容写入数据库
            Map<String, Object> paramMap = Map.of(
                    "dailyTableName", memLongTermMemory.getMemSixMysqlConfig().isUseOneTableMode() ? memLongTermMemory.getMemSixMysqlConfig().getSummaryTableName() : memLongTermMemory.getMemSixMysqlConfig().getDailyTableName(),
                    "workspaceId", memLongTermMemory.getWorkspaceId(),
                    "tag", date,
                    "content", markdown,
                    "embeddings", embeddings
            );
            String sql = StTemplate.render(SqlTemplate.UPDATE_DAILY_MEMORY_SQL, paramMap);
            int ret = memLongTermMemory.getJdbcTemplate().update(sql);
            log.info("Updated daily memory:{} in MySQL, affected rows: {}, sql: {}", date, ret, sql);
        } catch (IOException e) {
            log.error("Failed to write daily memory:{} to file: {}", date, e.getMessage());
            return Mono.just(ToolResultBlock.text("Failed to update daily memory: " + e.getMessage()));
        }
        return Mono.just(ToolResultBlock.text("success"));
    }
}
