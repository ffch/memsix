package cn.pomit.memsix.memory.file;

import cn.pomit.memsix.memory.AbstractMemLongTermMemory;
import cn.pomit.memsix.template.I18nTemplate;
import com.alibaba.fastjson2.JSONObject;
import cn.pomit.memsix.config.MemSixFileConfig;
import cn.pomit.memsix.message.MemoryMessage;
import cn.pomit.memsix.message.MemoryRecordCallBack;
import cn.pomit.memsix.template.AsyncTemplate;
import cn.pomit.memsix.template.StTemplate;
import cn.pomit.memsix.tool.ReadDailyForFileTool;
import cn.pomit.memsix.tool.UpdateDailyForFileTool;
import cn.pomit.memsix.tool.UpdateSummaryForFileTool;
import io.agentscope.core.ReActAgent;
import io.agentscope.core.message.Msg;
import io.agentscope.core.model.GenerateOptions;
import io.agentscope.core.model.OpenAIChatModel;
import io.agentscope.core.tool.Toolkit;
import lombok.Getter;
import lombok.extern.slf4j.Slf4j;
import org.apache.commons.lang3.StringUtils;
import org.apache.lucene.analysis.cn.smart.SmartChineseAnalyzer;
import org.apache.lucene.document.Document;
import org.apache.lucene.document.Field;
import org.apache.lucene.document.StringField;
import org.apache.lucene.document.TextField;
import org.apache.lucene.index.DirectoryReader;
import org.apache.lucene.index.IndexReader;
import org.apache.lucene.index.IndexWriter;
import org.apache.lucene.index.IndexWriterConfig;
import org.apache.lucene.queryparser.classic.ParseException;
import org.apache.lucene.queryparser.classic.QueryParser;
import org.apache.lucene.search.IndexSearcher;
import org.apache.lucene.search.Query;
import org.apache.lucene.search.TopDocs;
import org.apache.lucene.store.ByteBuffersDirectory;
import org.apache.lucene.store.Directory;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.FileVisitResult;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.SimpleFileVisitor;
import java.nio.file.attribute.BasicFileAttributes;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

@Slf4j
public class FileBasedMemLongTermMemory extends AbstractMemLongTermMemory {
    @Getter
    private final Path workingPath;
    private SmartChineseAnalyzer analyzer = new SmartChineseAnalyzer();
    private Directory ramDir;
    @Getter
    private String workspaceId;
    @Getter
    private final Path mainMemoryFile;
    @Getter
    private final Path memoryPath;

    @Getter
    private final Path vectorPath;
    @Getter
    private final MemSixFileConfig memSixFileConfig;
    private int topK = 5;

    public FileBasedMemLongTermMemory(MemSixFileConfig memSixFileConfig) {
        super(memSixFileConfig);
        this.memSixFileConfig = memSixFileConfig;
        this.workingPath = Path.of(memSixFileConfig.getWorkDirectory()).resolve(memSixFileConfig.getWorkspaceId());
        this.memoryPath = workingPath.resolve("memory");
        // 创建主内存文件
        this.mainMemoryFile = workingPath.resolve("MEMORY.md");
        this.vectorPath = workingPath.resolve("MEMORY.json");
        this.workspaceId = memSixFileConfig.getWorkspaceId();
        initializeDirectories();
    }

    private void initializeDirectories() {
        try {
            if (!Files.exists(workingPath)) {
                Files.createDirectories(workingPath);
            }
            if (!Files.exists(memoryPath)) {
                Files.createDirectories(memoryPath);
            }
            if (!Files.exists(mainMemoryFile)) {
                Files.createFile(mainMemoryFile);
                Files.writeString(mainMemoryFile, "# 长期记忆\n\n");
            }
            if (memSixFileConfig.isEnableVectorSearch()){
                if (!Files.exists(vectorPath)) {
                    Files.createFile(vectorPath);
                }
            }
            if (ramDir == null) {
                // 1. 使用内存目录，不写磁盘
                ramDir = new ByteBuffersDirectory();
                IndexWriterConfig config = new IndexWriterConfig(analyzer);

                // 2. 快速写入索引
                try (IndexWriter writer = new IndexWriter(ramDir, config)) {
                    indexDoc(writer, mainMemoryFile, "");
                    // 遍历目录下的文件
                    Files.walkFileTree(workingPath, new SimpleFileVisitor<Path>() {
                        @Override
                        public FileVisitResult visitFile(Path file, BasicFileAttributes attrs) throws IOException {
                            String fileName = file.getFileName().toString();
                            if (fileName.endsWith(".md")) {
                                indexDoc(writer, file, fileName.replace(".md", ""));
                            }
                            return FileVisitResult.CONTINUE;
                        }
                    });
                } catch (IOException e) {
                    throw new RuntimeException(e);
                }
            }
        } catch (IOException e) {
            throw new RuntimeException("初始化目录失败", e);
        }
    }

    /**
     * 将单个文件写入索引
     */
    private static void indexDoc(IndexWriter writer, Path file, String tag) throws IOException {
        String content = Files.readString(file);

        Document doc = new Document();

        // StringField: 不分词，作为整体存储（适合路径、ID）
        doc.add(new StringField("path", file.toFile().getName(), Field.Store.YES));
        doc.add(new StringField("tag", tag, Field.Store.YES));
        // TextField: 会被分词器拆分，用于全文搜索
        doc.add(new TextField("content", content, Field.Store.YES));

        writer.addDocument(doc);
        log.info("索引文件: " + file.toString());
    }

    @Override
    public List<MemoryMessage> retrieve(String query) {
        List<MemoryMessage> results = keywordsSearch(query);
        if (memSixFileConfig.isEnableVectorSearch() && memSixFileConfig.getEmbedModelConfig() != null){
            List<MemoryMessage> vectorResults = vectorSearch(query);
            if (vectorResults.isEmpty()){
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
        try{
            List<JSONObject> jsonObjects = new ArrayList<>();
            String jsonContent = Files.readString(vectorPath);
            if (StringUtils.isNotBlank(jsonContent)) {
                jsonObjects.add(JSONObject.parseObject(jsonContent));
            }
            Files.walkFileTree(workingPath, new SimpleFileVisitor<Path>() {
                @Override
                public FileVisitResult visitFile(Path file, BasicFileAttributes attrs) throws IOException {
                    String fileName = file.getFileName().toString();
                    if (fileName.endsWith(".json")) {
                        String content = Files.readString(file);
                        if (StringUtils.isNotBlank(content)) {
                            jsonObjects.add(JSONObject.parseObject(content));
                        }
                    }
                    return FileVisitResult.CONTINUE;
                }
            });
            if (jsonObjects.isEmpty()){
                return new ArrayList<>();
            }
            List<Float> queryEmbedding = getEmbedding(query);
            Map<String, Double> similarityMap = new HashMap<>();
            for (JSONObject jsonObject : jsonObjects) {
                if (jsonObject.containsKey("vector")){
                    List<Float> embedding = jsonObject.getJSONArray("vector").toJavaList(Float.class);
                    if (!embedding.isEmpty()){
                        String tag = jsonObject.getString("tag");
                        double similarity = cosineSimilarity(embedding, queryEmbedding);
                        similarityMap.put(tag, similarity);
                    }
                }
            }
            // 根据相似度排序并返回 topK
            return similarityMap.entrySet().stream()
                    .sorted(Map.Entry.<String, Double>comparingByValue().reversed())
                    .limit(topK)
                    .map(entry -> {
                        String tag = entry.getKey();
                        double similarity = entry.getValue();
                        try {
                            if (StringUtils.isBlank(tag)) {
                                return new MemoryMessage(Files.readString(mainMemoryFile), "", (float) similarity);
                            }
                            Path filePath = memoryPath.resolve(tag);
                            if (Files.exists(filePath)) {
                                return new MemoryMessage(Files.readString(filePath), tag, (float) similarity);
                            } else {
                                return new MemoryMessage("", tag, (float) similarity);
                            }
                        } catch (IOException e) {
                            return new MemoryMessage("", tag, 0f);
                        }
                    })
                    .toList();
        }catch (Exception e){
            throw new RuntimeException(e);
        }
    }

    public List<MemoryMessage> keywordsSearch(String query){
        // 3. 立即搜索
        try (IndexReader reader = DirectoryReader.open(ramDir)) {
            IndexSearcher searcher = new IndexSearcher(reader);
            // Lucene 默认就是 BM25

            QueryParser parser = new QueryParser("content", analyzer);
            Query queryParser = parser.parse(query);

            TopDocs docs = searcher.search(queryParser, topK);
            List<MemoryMessage> results = new ArrayList<>();
            log.info("搜索结果 (内存 BM25):");
            for (var hit : docs.scoreDocs) {
                Document d = searcher.doc(hit.doc);
                MemoryMessage message = new MemoryMessage(d.get("content"), d.get("tag"), hit.score);
                results.add(message);
                log.info(d.get("content") + " | 得分: " + hit.score);
            }

            return results;
        } catch (IOException | ParseException e) {
            throw new RuntimeException(e);
        }
    }

    @Override
    public MemoryRecordCallBack record(List<Msg> messages) {
        AsyncTemplate.submitTask(() -> {
            try {
                compactAndSwapSummary(messages);
                compactAndSwapDaily(messages);
            } catch (Throwable e) {
                log.error("长期记忆记录失败", e);
            }
        });
        return new MemoryRecordCallBack();
    }

    private String compactAndSwapSummary(List<Msg> messages){
        String time = LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss"));
        String previousMemory = "";
        try {
            if (Files.exists(mainMemoryFile)) {
                previousMemory = Files.readString(mainMemoryFile, StandardCharsets.UTF_8);
            }else{
                Files.createFile(mainMemoryFile);
            }
            String sysPrompt = StTemplate.render(I18nTemplate.getTemplate(memSixFileConfig.getLanguageTag(), "fileCompactTemplate"), Map.of(
                    "current_time", time, "previous_memory", previousMemory
            ));
            Toolkit toolkit = new Toolkit();
            UpdateSummaryForFileTool updateSummaryTool = new UpdateSummaryForFileTool(this);
            toolkit.registerTool(updateSummaryTool);
            ReActAgent agent = ReActAgent.builder()
                    .name(workspaceId + "的长期记忆助理")
                    .sysPrompt(sysPrompt)
                    .model(OpenAIChatModel.builder()
                            .apiKey(memSixFileConfig.getChatModelConfig().getApiKey())
                            .baseUrl(memSixFileConfig.getChatModelConfig().getBaseUrl())
                            .endpointPath(memSixFileConfig.getChatModelConfig().getEndpointPath())
                            .generateOptions(GenerateOptions.builder()
                                    .temperature(memSixFileConfig.getChatModelConfig().getTemperature())
                                    .additionalHeaders(memSixFileConfig.getChatModelConfig().getAdditionalHeaders() != null ? memSixFileConfig.getChatModelConfig().getAdditionalHeaders() : new HashMap<>())
                                    .build())
                            .stream(true)
                            .modelName(memSixFileConfig.getChatModelConfig().getModelName())
                            .build())
                    .maxIters(2)
                    .toolkit(toolkit)
                    .build();
            Msg response = agent.call(messages).block();
            return response.getTextContent();
        } catch (Exception e) {
            log.error("读取主内存文件失败", e);
            return "";
        }
    }

    private String compactAndSwapDaily(List<Msg> messages){
        String time = LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss"));
        try {
            if (!Files.exists(memoryPath)) {
                Files.createDirectory(memoryPath);
            }
            String sysPrompt = StTemplate.render(I18nTemplate.getTemplate(memSixFileConfig.getLanguageTag(), "fileDailyCompactTemplate"), Map.of(
                    "current_time", time
            ));
            Toolkit toolkit = new Toolkit();
            UpdateDailyForFileTool updateSummaryTool = new UpdateDailyForFileTool(this);
            ReadDailyForFileTool readDailyForFileTool = new ReadDailyForFileTool(memoryPath, memSixFileConfig.getLanguageTag());
            toolkit.registerTool(updateSummaryTool);
            toolkit.registerTool(readDailyForFileTool);
            ReActAgent agent = ReActAgent.builder()
                    .name(workspaceId + "的长期记忆助理")
                    .sysPrompt(sysPrompt)
                    .model(OpenAIChatModel.builder()
                            .apiKey(memSixFileConfig.getChatModelConfig().getApiKey())
                            .baseUrl(memSixFileConfig.getChatModelConfig().getBaseUrl())
                            .endpointPath(memSixFileConfig.getChatModelConfig().getEndpointPath())
                            .generateOptions(GenerateOptions.builder()
                                    .temperature(memSixFileConfig.getChatModelConfig().getTemperature())
                                    .additionalHeaders(memSixFileConfig.getChatModelConfig().getAdditionalHeaders() != null ? memSixFileConfig.getChatModelConfig().getAdditionalHeaders() : new HashMap<>())
                                    .build())
                            .stream(true)
                            .modelName(memSixFileConfig.getChatModelConfig().getModelName())
                            .build())
                    .maxIters(10)
                    .toolkit(toolkit)
                    .build();
            Msg response = agent.call(messages).block();
            return response.getTextContent();
        } catch (Exception e) {
            log.error("读取主内存文件失败", e);
            return "";
        }
    }

    @Override
    public void close() throws Exception {
        if (ramDir != null) {
            ramDir.close();
        }
    }
}
