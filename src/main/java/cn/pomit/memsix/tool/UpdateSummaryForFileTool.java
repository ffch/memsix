package cn.pomit.memsix.tool;

import cn.pomit.memsix.memory.file.FileBasedMemLongTermMemory;
import cn.pomit.memsix.template.I18nTemplate;
import com.alibaba.fastjson2.JSON;
import com.alibaba.fastjson2.JSONObject;
import io.agentscope.core.message.ToolResultBlock;
import io.agentscope.core.tool.AgentTool;
import io.agentscope.core.tool.ToolCallParam;
import lombok.extern.slf4j.Slf4j;
import org.apache.commons.lang3.StringUtils;
import reactor.core.publisher.Mono;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.List;
import java.util.Map;

@Slf4j
public class UpdateSummaryForFileTool implements AgentTool {
    private FileBasedMemLongTermMemory memLongTermMemory;

    public UpdateSummaryForFileTool(FileBasedMemLongTermMemory memLongTermMemory) {
        this.memLongTermMemory = memLongTermMemory;
    }

    @Override
    public String getName() {
        return I18nTemplate.getTemplate(memLongTermMemory.getMemSixFileConfig().getLanguageTag(), "updateSummaryToolName");
    }

    @Override
    public String getDescription() {
        return I18nTemplate.getTemplate(memLongTermMemory.getMemSixFileConfig().getLanguageTag(), "updateSummaryToolDesc");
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
            if (StringUtils.isBlank(markdown)) {
                return Mono.just(ToolResultBlock.text("Markdown content cannot be empty"));
            }
            Files.writeString(memLongTermMemory.getMainMemoryFile(), markdown);
            log.info("Summary updated successfully at {}", markdown);
            if (memLongTermMemory.getMemSixFileConfig().isEnableVectorSearch() && memLongTermMemory.getMemSixFileConfig().getEmbedModelConfig() != null){
                // 生成embedding并保存到vectorPath
                List<Float> embedding = memLongTermMemory.getEmbedding(markdown);
                JSONObject jsonObject = new JSONObject();
                jsonObject.put("tag", "");
                jsonObject.put("vector", embedding);
                Files.writeString(memLongTermMemory.getVectorPath(), jsonObject.toJSONString(), StandardCharsets.UTF_8);
            }
        } catch (IOException e) {
            log.error("Failed to write summary to file: {}", e.getMessage());
            return Mono.just(ToolResultBlock.text("Failed to update summary: " + e.getMessage()));
        }
        return Mono.just(ToolResultBlock.text("success"));
    }
}
