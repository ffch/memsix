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
import org.springframework.jdbc.core.RowMapperResultSetExtractor;
import reactor.core.publisher.Mono;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

@Slf4j
public class ReadDailyForMysqlTool implements AgentTool {
    private MysqlBasedMemLongTermMemory memLongTermMemory;

    public ReadDailyForMysqlTool(MysqlBasedMemLongTermMemory memLongTermMemory) {
        this.memLongTermMemory = memLongTermMemory;
    }

    @Override
    public String getName() {
        return I18nTemplate.getTemplate(memLongTermMemory.getMemSixMysqlConfig().getLanguageTag(), "readDateFileToolName");
    }

    @Override
    public String getDescription() {
        return I18nTemplate.getTemplate(memLongTermMemory.getMemSixMysqlConfig().getLanguageTag(), "readDateFileToolDesc");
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
        log.info("调用ReadDailyForMysqlTool，日期参数: {}", date);
        Map<String, Object> paramMap = new HashMap<>(Map.of(
                "dailyTableName", memLongTermMemory.getMemSixMysqlConfig().isUseOneTableMode() ? memLongTermMemory.getMemSixMysqlConfig().getSummaryTableName() : memLongTermMemory.getMemSixMysqlConfig().getDailyTableName(),
                "workspaceId", memLongTermMemory.getWorkspaceId(),
                "tag", "and tag = '" + date + "'"
        ));
        String sql = StTemplate.render(SqlTemplate.GET_DAILY_MEMORY_SQL, paramMap);
        List<String> contentList = memLongTermMemory.getJdbcTemplate().query(sql, new RowMapperResultSetExtractor<>((rs, rowNum) -> rs.getString("content")));
        if (contentList == null || contentList.isEmpty()) {
            return Mono.just(ToolResultBlock.text(""));
        }
        String content = contentList.get(0);
        return Mono.just(ToolResultBlock.text(content == null ? "" : content));
    }
}
