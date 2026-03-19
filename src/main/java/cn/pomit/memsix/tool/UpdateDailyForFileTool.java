package cn.pomit.memsix.tool;

import cn.pomit.memsix.memory.file.FileBasedMemLongTermMemory;
import cn.pomit.memsix.template.I18nTemplate;
import com.alibaba.fastjson2.JSON;
import com.alibaba.fastjson2.JSONObject;
import io.agentscope.core.message.ToolResultBlock;
import io.agentscope.core.tool.AgentTool;
import io.agentscope.core.tool.ToolCallParam;
import lombok.extern.slf4j.Slf4j;
import reactor.core.publisher.Mono;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.List;
import java.util.Map;

@Slf4j
public class UpdateDailyForFileTool implements AgentTool {
    private FileBasedMemLongTermMemory memLongTermMemory;

    public UpdateDailyForFileTool(FileBasedMemLongTermMemory memLongTermMemory) {
        this.memLongTermMemory = memLongTermMemory;
    }
    @Override
    public String getName() {
        return I18nTemplate.getTemplate(memLongTermMemory.getMemSixFileConfig().getLanguageTag(), "writeDateFileToolName");
    }

    @Override
    public String getDescription() {
        return I18nTemplate.getTemplate(memLongTermMemory.getMemSixFileConfig().getLanguageTag(), "writeDateFileToolDesc");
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
            if (markdown == null || markdown.isBlank()) {
                log.warn("Received empty markdown content for date: {}", date);
                return Mono.just(ToolResultBlock.text("Markdown content cannot be empty"));
            }
            Files.writeString(memLongTermMemory.getMemoryPath().resolve(date + ".md"), markdown);
            log.info("Daily memory:{} updated successfully at {}", date, markdown);
            if (memLongTermMemory.getMemSixFileConfig().isEnableVectorSearch() && memLongTermMemory.getMemSixFileConfig().getEmbedModelConfig() != null){
                // 生成embedding并保存到vectorPath
                List<Float> embedding = memLongTermMemory.getEmbedding(markdown);
                JSONObject jsonObject = new JSONObject();
                jsonObject.put("tag", date);
                jsonObject.put("vector", embedding);
                Files.writeString(memLongTermMemory.getMemoryPath().resolve(date + ".json"), jsonObject.toJSONString(), StandardCharsets.UTF_8);
            }
        } catch (IOException e) {
            log.error("Failed to write daily memory:{} to file: {}", date, e.getMessage());
            return Mono.just(ToolResultBlock.text("Failed to update daily memory: " + e.getMessage()));
        }
        return Mono.just(ToolResultBlock.text("success"));
    }
}
