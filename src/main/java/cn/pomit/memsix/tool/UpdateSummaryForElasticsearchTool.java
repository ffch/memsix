package cn.pomit.memsix.tool;

import cn.pomit.memsix.memory.AbstractMemLongTermMemory;
import cn.pomit.memsix.memory.vector.ElasticsearchLongTermMemory;
import cn.pomit.memsix.message.ElasticsearchVectorDocument;
import cn.pomit.memsix.template.I18nTemplate;
import co.elastic.clients.elasticsearch._types.Refresh;
import com.alibaba.fastjson2.JSON;
import io.agentscope.core.message.ToolResultBlock;
import io.agentscope.core.tool.AgentTool;
import io.agentscope.core.tool.ToolCallParam;
import lombok.extern.slf4j.Slf4j;
import reactor.core.publisher.Mono;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Map;

@Slf4j
public class UpdateSummaryForElasticsearchTool implements AgentTool {
    private ElasticsearchLongTermMemory memLongTermMemory;

    public UpdateSummaryForElasticsearchTool(ElasticsearchLongTermMemory memLongTermMemory) {
        this.memLongTermMemory = memLongTermMemory;
    }

    @Override
    public String getName() {
        return I18nTemplate.getTemplate(memLongTermMemory.getElasticsearchMemSixConfig().getLanguageTag(), "updateSummaryToolName");
    }

    @Override
    public String getDescription() {
        return I18nTemplate.getTemplate(memLongTermMemory.getElasticsearchMemSixConfig().getLanguageTag(), "updateSummaryToolDesc");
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
            List<Float> vector = memLongTermMemory.getEmbedding(markdown);

            ElasticsearchVectorDocument doc = new ElasticsearchVectorDocument();
            doc.setWorkspaceId(memLongTermMemory.getWorkspaceId());
            doc.setTag(AbstractMemLongTermMemory.SUMMARY_TAG);
            doc.setContent(markdown);
            doc.setVector(vector);
            doc.setMetadata(Map.of("updated_at", LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss"))));

            memLongTermMemory.getClient().index(i -> i
                    .index(memLongTermMemory.getIndexName())
                    .id(memLongTermMemory.getSummaryDocId())
                    .document(doc)
                    .refresh(Refresh.True)
            );
            log.info("Successfully upserted document [ID: {}] with tag [{}] for workspace [{}].", memLongTermMemory.getSummaryDocId(),
                    AbstractMemLongTermMemory.SUMMARY_TAG, memLongTermMemory.getWorkspaceId());
        } catch (Exception e) {
            log.error("Failed to write summary to file: {}", e.getMessage());
            return Mono.just(ToolResultBlock.text("Failed to update summary: " + e.getMessage()));
        }
        return Mono.just(ToolResultBlock.text("success"));
    }
}
