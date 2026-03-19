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

import java.util.HashMap;
import java.util.List;
import java.util.Map;

@Slf4j
public class UpdateSummaryForMysqlTool implements AgentTool {
    private MysqlBasedMemLongTermMemory memLongTermMemory;

    public UpdateSummaryForMysqlTool(MysqlBasedMemLongTermMemory memLongTermMemory) {
        this.memLongTermMemory = memLongTermMemory;
    }

    @Override
    public String getName() {
        return I18nTemplate.getTemplate(memLongTermMemory.getMemSixMysqlConfig().getLanguageTag(), "updateSummaryToolName");
    }

    @Override
    public String getDescription() {
        return I18nTemplate.getTemplate(memLongTermMemory.getMemSixMysqlConfig().getLanguageTag(), "updateSummaryToolDesc");
    }

    @Override
    public Map<String, Object> getParameters() {
        String schema = """
                {
                    "type": "object",
                    "properties": {
                        "markdown": {
                            "type": "string",
                            "description": "更新后的总结内容，markdown格式"
                        }
                    },
                    "required": [
                        "markdown"
                    ]
                }
                """;
        return JSON.parseObject(schema);
    }

    @Override
    public Mono<ToolResultBlock> callAsync(ToolCallParam param) {
        String markdown = (String) param.getInput().get("markdown");
        try {
            String embeddings = "";
            if (memLongTermMemory.getMemSixMysqlConfig().isEnableVectorSearch() && memLongTermMemory.getMemSixMysqlConfig().getEmbedModelConfig() != null) {
                List<Float> embeddingsArray = memLongTermMemory.getEmbedding(markdown);
                if (embeddingsArray != null) {
                    embeddings = JSON.toJSONString(embeddingsArray);
                }
            }
            // 更新后内容写入数据库
            Map<String, Object> paramMap = new HashMap<>(Map.of(
                    "summaryTableName", memLongTermMemory.getMemSixMysqlConfig().getSummaryTableName(),
                    "workspaceId", memLongTermMemory.getWorkspaceId(),
                    "tagCol", "",
                    "tagValue", "",
                    "content", markdown,
                    "embeddings", embeddings
            ));
            // 读MySQL存储的主记忆
            if (memLongTermMemory.getMemSixMysqlConfig().isUseOneTableMode()) {
                paramMap.put("tagCol", ", tag");
                paramMap.put("tagValue", ", ''");
            }
            String sql = StTemplate.render(SqlTemplate.UPDATE_SUMMARY_MEMORY_SQL, paramMap);
            int ret = memLongTermMemory.getJdbcTemplate().update(sql);
            log.info("Updated summary memory in MySQL, affected rows: {}, sql: {}", ret, sql);
        } catch (Exception e) {
            log.error("Failed to write summary to file: {}", e.getMessage());
            return Mono.just(ToolResultBlock.text("Failed to update summary: " + e.getMessage()));
        }
        return Mono.just(ToolResultBlock.text("success"));
    }
}
