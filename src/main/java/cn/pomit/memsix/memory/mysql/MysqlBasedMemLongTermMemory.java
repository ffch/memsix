package cn.pomit.memsix.memory.mysql;

import cn.pomit.memsix.config.MemSixMysqlConfig;
import cn.pomit.memsix.memory.AbstractMemLongTermMemory;
import cn.pomit.memsix.message.MemoryMessage;
import cn.pomit.memsix.message.MemoryRecordCallBack;
import cn.pomit.memsix.message.MemoryVectorMessage;
import cn.pomit.memsix.template.AsyncTemplate;
import cn.pomit.memsix.template.SqlTemplate;
import cn.pomit.memsix.template.StTemplate;
import cn.pomit.memsix.tool.ReadDailyForMysqlTool;
import cn.pomit.memsix.tool.UpdateDailyForMysqlTool;
import cn.pomit.memsix.tool.UpdateSummaryForMysqlTool;
import com.alibaba.fastjson2.JSONArray;
import io.agentscope.core.message.Msg;
import io.agentscope.core.tool.AgentTool;
import lombok.Getter;
import lombok.extern.slf4j.Slf4j;
import org.apache.commons.lang3.StringUtils;
import org.apache.lucene.analysis.Analyzer;
import org.apache.lucene.analysis.TokenStream;
import org.apache.lucene.analysis.cn.smart.SmartChineseAnalyzer;
import org.apache.lucene.analysis.tokenattributes.CharTermAttribute;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapperResultSetExtractor;

import java.io.IOException;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

@Slf4j
public class MysqlBasedMemLongTermMemory extends AbstractMemLongTermMemory {
    @Getter
    private String workspaceId;
    @Getter
    private MemSixMysqlConfig memSixMysqlConfig;
    @Getter
    private JdbcTemplate jdbcTemplate;

    private int topK = 5;

    public MysqlBasedMemLongTermMemory(MemSixMysqlConfig memSixMysqlConfig) {
        super(memSixMysqlConfig);
        this.memSixMysqlConfig = memSixMysqlConfig;
        this.jdbcTemplate = memSixMysqlConfig.getJdbcTemplate();
        this.workspaceId = memSixMysqlConfig.getWorkspaceId();
    }
    @Override
    public List<MemoryMessage> retrieve(String query) {
        List<MemoryMessage> results = keywordsSearch(query);
        if (memSixMysqlConfig.isEnableVectorSearch() && memSixMysqlConfig.getEmbedModelConfig() != null){
            List<MemoryMessage> vectorResults = vectorSearch(query);
            if (vectorResults == null || vectorResults.isEmpty()){
                return results;
            }
            // 合并结果，简单去重（可以根据实际需求调整合并策略）
            Map<String, MemoryMessage> resultMap = new HashMap<>();
            for (MemoryMessage msg : results) {
                resultMap.put(msg.getTag(), msg);
            }
            for (MemoryMessage msg : vectorResults) {
                if (StringUtils.isBlank(msg.getContent())){
                    // 向量搜索结果没有内容，说明对应的文件可能被删除了，跳过这个结果
                    continue;
                }
                if (resultMap.containsKey(msg.getTag())) {
                    // 如果已经存在，取相似度更高的那个
                    MemoryMessage existing = resultMap.get(msg.getTag());
                    existing.setScore(Math.max(existing.getScore(), msg.getScore()));
                } else {
                    resultMap.put(msg.getTag(), msg);
                }
            }
            // 取resultMap中的前topK个结果
            return resultMap.values().stream()
                    .sorted((a, b) -> Float.compare(b.getScore(), a.getScore()))
                    .limit(topK)
                    .toList();
        }else{
            return results;
        }
    }

    public List<MemoryMessage> vectorSearch(String query){
        Map<String, Object> paramMap = new HashMap<>(Map.of(
                "summaryTableName", memSixMysqlConfig.getSummaryTableName(),
                "dailyTableName", memSixMysqlConfig.getDailyTableName(),
                "workspaceId", workspaceId,
                "tag", ""
        ));
        List<MemoryVectorMessage> memoryMessageList;
        if (memSixMysqlConfig.isUseOneTableMode()) {
            paramMap.put("tag", "tag as tag,");
            String sql = StTemplate.render(memSixMysqlConfig.getSummaryVectorSqlTemplate(), paramMap);
            memoryMessageList = jdbcTemplate.query(sql, new RowMapperResultSetExtractor<>((rs, rowNum) -> new MemoryVectorMessage(rs.getString("content"), rs.getString("tag"), rs.getString("embeddings"))));
        } else {
            String sql = StTemplate.render(memSixMysqlConfig.getSummaryVectorSqlTemplate(), paramMap);
            memoryMessageList = jdbcTemplate.query(sql, new RowMapperResultSetExtractor<>((rs, rowNum) -> new MemoryVectorMessage(rs.getString("content"), "", rs.getString("embeddings"))));
            String dailySql = StTemplate.render(memSixMysqlConfig.getDailyVectorSqlTemplate(), paramMap);
            List<MemoryVectorMessage> dailyMemoryMessageList = jdbcTemplate.query(dailySql, new RowMapperResultSetExtractor<>((rs, rowNum) -> new MemoryVectorMessage(rs.getString("content"), rs.getString("tag"), rs.getString("embeddings"))));
            if (memoryMessageList == null){
                memoryMessageList = new ArrayList<>();
            }
            if (dailyMemoryMessageList != null) {
                memoryMessageList.addAll(dailyMemoryMessageList);
            }
        }
        try{
            if (memoryMessageList == null || memoryMessageList.isEmpty()){
                return null;
            }
            List<Float> queryEmbedding = getEmbedding(query);
            Map<String, MemoryMessage> similarityMap = new HashMap<>();
            for (MemoryVectorMessage memoryVectorMessage : memoryMessageList) {
                if (StringUtils.isNotBlank(memoryVectorMessage.getEmbeddings())){
                    List<Float> embedding = JSONArray.parseArray(memoryVectorMessage.getEmbeddings()).toJavaList(Float.class);
                    if (!embedding.isEmpty() && embedding.size() == queryEmbedding.size()){
                        String tag = memoryVectorMessage.getTag();
                        double similarity = cosineSimilarity(embedding, queryEmbedding);
                        similarityMap.put(tag, new MemoryMessage(memoryVectorMessage.getContent(), tag, (float) similarity));
                    }else{
                        log.warn("Embedding维度不匹配，跳过这个记忆，tag: {}, content: {}", memoryVectorMessage.getTag(), memoryVectorMessage.getContent());
                    }
                }
            }
            // 根据相似度排序并返回 topK
            return similarityMap.entrySet().stream()
                    .sorted((a, b) -> Float.compare(b.getValue().getScore(), a.getValue().getScore()))
                    .limit(topK)
                    .map(Map.Entry::getValue)
                    .toList();
        }catch (Exception e){
            throw new RuntimeException(e);
        }
    }

    public List<MemoryMessage> keywordsSearch(String query){
        try {
            List<String> tokens = split(query);
            Map<String, Object> paramMap = new HashMap<>(Map.of(
                    "tokens", String.join(" ", tokens),
                    "summaryTableName", memSixMysqlConfig.getSummaryTableName(),
                    "dailyTableName", memSixMysqlConfig.getDailyTableName(),
                    "workspaceId", workspaceId,
                    "topK", topK,
                    "tag", ""
            ));
            List<MemoryMessage> memoryMessageList;
            if (memSixMysqlConfig.isUseOneTableMode()) {
                paramMap.put("tag", "tag as tag,");
                String sql = StTemplate.render(memSixMysqlConfig.getSummarySqlTemplate(), paramMap);
                memoryMessageList = jdbcTemplate.query(sql, new RowMapperResultSetExtractor<>((rs, rowNum) -> new MemoryMessage(rs.getString("content"), rs.getString("tag"), rs.getFloat("score"))));
            } else {
                String sql = StTemplate.render(memSixMysqlConfig.getSummarySqlTemplate(), paramMap);
                memoryMessageList = jdbcTemplate.query(sql, new RowMapperResultSetExtractor<>((rs, rowNum) -> new MemoryMessage(rs.getString("content"), "", rs.getFloat("score"))));
                String dailySql = StTemplate.render(memSixMysqlConfig.getDailySqlTemplate(), paramMap);
                List<MemoryMessage> dailyMemoryMessageList = jdbcTemplate.query(dailySql, new RowMapperResultSetExtractor<>((rs, rowNum) -> new MemoryMessage(rs.getString("content"), rs.getString("tag"), rs.getFloat("score"))));
                if (memoryMessageList == null){
                    memoryMessageList = new ArrayList<>();
                }
                if (dailyMemoryMessageList != null) {
                    memoryMessageList.addAll(dailyMemoryMessageList);
                }
            }
            return memoryMessageList != null ? memoryMessageList : new ArrayList<>();
        } catch (Exception e){
            log.error("分词失败", e);
        }
        return null;
    }

    @Override
    public MemoryRecordCallBack record(List<Msg> messages) {
        AsyncTemplate.submitTask(() -> {
            log.info("异步执行中，准备压缩和替换记忆");
            compactAndSwapSummary(messages);
            compactAndSwapDaily(messages);
            log.info("异步执行完毕，完成记忆的压缩和替换");
        });
        return new MemoryRecordCallBack();
    }

    @Override
    protected String previousSummaryMemory() throws Exception {
        Map<String, Object> paramMap = new HashMap<>(Map.of(
                "summaryTableName", memSixMysqlConfig.getSummaryTableName(),
                "dailyTableName", memSixMysqlConfig.getDailyTableName(),
                "workspaceId", workspaceId,
                "tag", ""
        ));
        // 读MySQL存储的主记忆
        if (memSixMysqlConfig.isUseOneTableMode()) {
            paramMap.put("tag", "and tag = ''");
        }
        String sql = StTemplate.render(SqlTemplate.GET_SUMMARY_MEMORY_SQL, paramMap);
        List<String> previousMemoryList = jdbcTemplate.query(sql, new RowMapperResultSetExtractor<>((rs, rowNum) -> rs.getString("content")));
        String previousMemory = "";
        if (previousMemoryList != null && !previousMemoryList.isEmpty()){
            previousMemory = previousMemoryList.get(0);
        }
        return previousMemory;
    }

    @Override
    protected List<AgentTool> updateSummaryTools() {
        UpdateSummaryForMysqlTool updateSummaryTool = new UpdateSummaryForMysqlTool(this);
        return List.of(updateSummaryTool);
    }

    @Override
    protected List<AgentTool> updateDailyTools() {
        UpdateDailyForMysqlTool updateSummaryTool = new UpdateDailyForMysqlTool(this);
        ReadDailyForMysqlTool readDailyForFileTool = new ReadDailyForMysqlTool(this);
        return List.of(updateSummaryTool, readDailyForFileTool);
    }

    /**
     * 打印分词结果的工具方法
     */
    public List<String> split(String text) throws IOException {
        List<String> tokens = new ArrayList<>();
        try (Analyzer analyzer = new SmartChineseAnalyzer()) {
            // 获取 TokenStream (分词流)
            try (TokenStream tokenStream = analyzer.tokenStream("content", text)) {
                // 获取词元文本属性
                CharTermAttribute charTermAttribute = tokenStream.addAttribute(CharTermAttribute.class);

                // 必须先调用 reset
                tokenStream.reset();

                // 遍历所有 token
                while (tokenStream.incrementToken()) {
                    tokens.add(charTermAttribute.toString());
                }

                tokenStream.end();
            }
        }
        return tokens;
    }

    @Override
    public void close() throws Exception {

    }
}
