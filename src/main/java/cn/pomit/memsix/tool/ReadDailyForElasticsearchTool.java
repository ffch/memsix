package cn.pomit.memsix.tool;

import cn.pomit.memsix.memory.vector.ElasticsearchLongTermMemory;
import cn.pomit.memsix.message.ElasticsearchVectorDocument;
import cn.pomit.memsix.template.I18nTemplate;
import co.elastic.clients.elasticsearch.core.search.Hit;
import com.alibaba.fastjson2.JSON;
import io.agentscope.core.message.ToolResultBlock;
import io.agentscope.core.tool.AgentTool;
import io.agentscope.core.tool.ToolCallParam;
import lombok.extern.slf4j.Slf4j;
import reactor.core.publisher.Mono;

import java.util.Map;

@Slf4j
public class ReadDailyForElasticsearchTool implements AgentTool {
    private ElasticsearchLongTermMemory memLongTermMemory;

    public ReadDailyForElasticsearchTool(ElasticsearchLongTermMemory memLongTermMemory) {
        this.memLongTermMemory = memLongTermMemory;
    }

    @Override
    public String getName() {
        return I18nTemplate.getTemplate(memLongTermMemory.getElasticsearchMemSixConfig().getLanguageTag(), "readDateFileToolName");
    }

    @Override
    public String getDescription() {
        return I18nTemplate.getTemplate(memLongTermMemory.getElasticsearchMemSixConfig().getLanguageTag(), "readDateFileToolDesc");
    }

    @Override
    public Map<String, Object> getParameters() {
        String schema = """
                {
                    "type": "object",
                    "properties": {
                        "date": {
                            "type": "string",
                            "description": "需要读取的记忆日期，格式为YYYY-MM-DD"
                        }
                    },
                    "required": [
                        "date"
                    ]
                }
                """;
        return JSON.parseObject(schema);
    }

    @Override
    public Mono<ToolResultBlock> callAsync(ToolCallParam param) {
        String date = (String) param.getInput().get("date");
        Hit<ElasticsearchVectorDocument> latestSummaryHit = memLongTermMemory.findLatestDocumentByTag(date);
        String content = "";
        if (latestSummaryHit != null) {
            if (latestSummaryHit.source() != null) {
                content = latestSummaryHit.source().getContent();
            }
            memLongTermMemory.getDailyDocMap().put(date, latestSummaryHit.id());
        }
        return Mono.just(ToolResultBlock.text(content));
    }
}
