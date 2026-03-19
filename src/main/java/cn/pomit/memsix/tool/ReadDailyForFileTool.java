package cn.pomit.memsix.tool;

import cn.pomit.memsix.template.I18nTemplate;
import com.alibaba.fastjson2.JSON;
import cn.pomit.memsix.enums.LanguageTag;
import io.agentscope.core.message.ToolResultBlock;
import io.agentscope.core.tool.AgentTool;
import io.agentscope.core.tool.ToolCallParam;
import lombok.extern.slf4j.Slf4j;
import reactor.core.publisher.Mono;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Map;

@Slf4j
public class ReadDailyForFileTool implements AgentTool {
    private Path memoryPath;

    private LanguageTag languageTag = LanguageTag.ZH_CN;

    public ReadDailyForFileTool(Path memoryPath, LanguageTag languageTag) {
        this.memoryPath = memoryPath;
        this.languageTag = languageTag;
    }

    public ReadDailyForFileTool(Path memoryPath) {
        this.memoryPath = memoryPath;
    }
    @Override
    public String getName() {
        return I18nTemplate.getTemplate(languageTag, "readDateFileToolName");
    }

    @Override
    public String getDescription() {
        return I18nTemplate.getTemplate(languageTag, "readDateFileToolDesc");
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
        String content = "";
        try {
            content = Files.readString(memoryPath.resolve(date + ".md"));
        } catch (IOException e) {
            log.error("Failed to read file:{} content: {}",date, e.getMessage());
            return Mono.just(ToolResultBlock.text(""));
        }
        return Mono.just(ToolResultBlock.text(content));
    }
}
