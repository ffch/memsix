package cn.pomit.memsix.tool;

import cn.pomit.memsix.memory.AbstractMemLongTermMemory;
import cn.pomit.memsix.memory.vector.ElasticsearchLongTermMemory;
import cn.pomit.memsix.message.ElasticsearchVectorDocument;
import cn.pomit.memsix.template.I18nTemplate;
import co.elastic.clients.elasticsearch._types.Refresh;
import co.elastic.clients.elasticsearch.core.search.Hit;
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
public class UpdateDailyForElasticsearchTool implements AgentTool {
    private ElasticsearchLongTermMemory memLongTermMemory;

    public UpdateDailyForElasticsearchTool(ElasticsearchLongTermMemory memLongTermMemory) {
        this.memLongTermMemory = memLongTermMemory;
    }
    @Override
    public String getName() {
        return I18nTemplate.getTemplate(memLongTermMemory.getElasticsearchMemSixConfig().getLanguageTag(), "writeDateFileToolName");
    }

    @Override
    public String getDescription() {
        return I18nTemplate.getTemplate(memLongTermMemory.getElasticsearchMemSixConfig().getLanguageTag(), "writeDateFileToolDesc");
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
        try {
            String docId = memLongTermMemory.getDailyDocMap().get(date);
            if (docId == null) {
                Hit<ElasticsearchVectorDocument> latestSummaryHit = memLongTermMemory.findLatestDocumentByTag(date);
                if (latestSummaryHit != null) {
                    docId = latestSummaryHit.id();
                    memLongTermMemory.getDailyDocMap().put(date, docId);
                }
            }
            List<Float> vector = memLongTermMemory.getEmbedding(markdown);

            ElasticsearchVectorDocument doc = new ElasticsearchVectorDocument();
            doc.setWorkspaceId(memLongTermMemory.getWorkspaceId());
            doc.setTag(date);
            doc.setContent(markdown);
            doc.setVector(vector);
            doc.setMetadata(Map.of("updated_at", LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss"))));

            String finalDocId = docId;
            memLongTermMemory.getClient().index(i -> i
                    .index(memLongTermMemory.getIndexName())
                    .id(finalDocId)
                    .document(doc)
                    .refresh(Refresh.True)
            );
            log.info("Successfully upserted document [ID: {}] with tag [{}] for workspace [{}].", docId, AbstractMemLongTermMemory.SUMMARY_TAG, memLongTermMemory.getWorkspaceId());
        } catch (Exception e) {
            log.error("Failed to write summary to file: {}", e.getMessage());
            return Mono.just(ToolResultBlock.text("Failed to update summary: " + e.getMessage()));
        }
        return Mono.just(ToolResultBlock.text("success"));
    }
}
