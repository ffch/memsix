package cn.pomit.memsix.memory.vector;


import cn.pomit.memsix.config.MemSixElasticsearchConfig;
import cn.pomit.memsix.memory.AbstractMemLongTermMemory;
import cn.pomit.memsix.message.ElasticsearchVectorDocument;
import cn.pomit.memsix.message.MemoryMessage;
import cn.pomit.memsix.message.MemoryRecordCallBack;
import cn.pomit.memsix.template.AsyncTemplate;
import cn.pomit.memsix.template.I18nTemplate;
import cn.pomit.memsix.template.StTemplate;
import cn.pomit.memsix.tool.ReadDailyForElasticsearchTool;
import cn.pomit.memsix.tool.UpdateDailyForElasticsearchTool;
import cn.pomit.memsix.tool.UpdateSummaryForElasticsearchTool;
import co.elastic.clients.elasticsearch.ElasticsearchClient;
import co.elastic.clients.elasticsearch._types.mapping.DenseVectorSimilarity;
import co.elastic.clients.elasticsearch.core.SearchRequest;
import co.elastic.clients.elasticsearch.core.SearchResponse;
import co.elastic.clients.elasticsearch.core.search.Hit;
import co.elastic.clients.elasticsearch.indices.CreateIndexRequest;
import co.elastic.clients.elasticsearch.indices.ExistsRequest;
import co.elastic.clients.transport.ElasticsearchTransport;
import co.elastic.clients.transport.ElasticsearchTransportConfig;
import co.elastic.clients.transport.rest5_client.Rest5ClientTransport;
import io.agentscope.core.ReActAgent;
import io.agentscope.core.message.Msg;
import io.agentscope.core.model.GenerateOptions;
import io.agentscope.core.model.OpenAIChatModel;
import io.agentscope.core.tool.AgentTool;
import io.agentscope.core.tool.Toolkit;
import lombok.extern.slf4j.Slf4j;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.IOException;
import java.net.URI;
import java.net.URISyntaxException;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

@Slf4j
public class ElasticsearchLongTermMemory extends AbstractMemLongTermMemory {

    private static final Logger logger = LoggerFactory.getLogger(ElasticsearchLongTermMemory.class);

    private final ElasticsearchClient client;
    private final String indexName;
    private final String workspaceId;

    private String summaryDocId;

    private Map<String, String> dailyDocMap = new HashMap<>();

    private final MemSixElasticsearchConfig memSixElasticsearchConfig;

    /**
     * 构造函数，初始化 Elasticsearch 客户端和配置。
     *
     * @param memSixElasticsearchConfig ES 集群地址，例如 "http://localhost:9200"
     */
    public ElasticsearchLongTermMemory(MemSixElasticsearchConfig memSixElasticsearchConfig) {
        super(memSixElasticsearchConfig);
        this.indexName = memSixElasticsearchConfig.getIndexName();
        this.memSixElasticsearchConfig = memSixElasticsearchConfig;
        this.workspaceId = memSixElasticsearchConfig.getWorkspaceId();
        this.summaryDocId = null;
        ElasticsearchTransportConfig rest5ClientTransport = new ElasticsearchTransportConfig.Builder()
                .hosts(memSixElasticsearchConfig.getHosts().stream()
                        .map(uri -> {
                            try {
                                return new URI(uri);
                            } catch (URISyntaxException e) {
                                log.error("Invalid URI syntax for host: {}", uri, e);
                                return null;
                            }
                        })
                        .filter(java.util.Objects::nonNull)
                        .collect(Collectors.toList())
                )
                .usernameAndPassword(memSixElasticsearchConfig.getUsername(), memSixElasticsearchConfig.getPassword())
                .apiKey(memSixElasticsearchConfig.getApiKey())
                .token(memSixElasticsearchConfig.getToken())
                .build();
        // 2. 创建传输层
        ElasticsearchTransport transport = new Rest5ClientTransport(rest5ClientTransport);

        // 3. 创建 API 客户端
        this.client = new ElasticsearchClient(transport);

        // 初始化索引
        createIndexIfNotExists();
    }

    /**
     * 如果索引不存在，则创建它。
     * 这对应于 Python 代码中的 create_collection。
     */
    private void createIndexIfNotExists() {
        try {
            boolean exists = client.indices().exists(new ExistsRequest.Builder().index(indexName).build()).value();
            if (exists) {
                logger.info("Index [{}] already exists.", indexName);
                return;
            }

            // 定义索引的 mapping 和 settings
            CreateIndexRequest createRequest = new CreateIndexRequest.Builder()
                    .index(indexName)
                    .mappings(m -> m
                            .properties("tag", p -> p.keyword(t -> t))
                            .properties("workspace_id", p -> p.keyword(k -> k))
                            .properties("content", p -> p.text(t -> t))
                            .properties("vector", p -> p.denseVector(dv -> dv
                                    .dims(memSixElasticsearchConfig.getEmbedModelConfig().getDimensions())
                                    .index(true)
                                    .similarity(DenseVectorSimilarity.Cosine) // 或 l2_norm, dot_product
                            ))
                            .properties("metadata", p -> p.object(o -> o.enabled(true)))
                    )
                    .settings(s -> s
                            .numberOfShards("5")
                            .numberOfReplicas("1")
                            .refreshInterval(r -> r.time("1s"))
                    )
                    .build();

            client.indices().create(createRequest);
            logger.info("Created index [{}] with vector dimension [{}].", indexName, memSixElasticsearchConfig.getEmbedModelConfig().getDimensions());

        } catch (IOException e) {
            logger.error("Failed to create index [{}]", indexName, e);
            throw new RuntimeException("Failed to initialize Elasticsearch index", e);
        }
    }


    /**
     * 实现 retrieve 方法，对应 Python 中的 search。
     *
     * @param query 查询文本
     * @return 匹配的内存消息列表
     */
    @Override
    public List<MemoryMessage> retrieve(String query) {
        try {
            // 1. 为查询文本生成嵌入向量
            List<Float> queryVector = getEmbedding(query);
            int limit = 5; // 默认或从参数获取
            int numCandidates = limit * 2; // 默认或从参数获取
            // 2. 构建 kNN 搜索请求
            SearchRequest searchRequest = new SearchRequest.Builder()
                    .index(indexName)
                    .knn(k -> k
                            .field("vector")
                            .queryVector(queryVector)
                            .k(limit)
                            .numCandidates(numCandidates)
                            .filter(f -> f
                                    .term(t -> t
                                            .field("workspace_id")
                                            .value(this.workspaceId)
                                    )
                            )
                    )
                    .size(limit)
                    .build();

            // 3. 执行搜索
            // VectorDocument.class 告诉客户端如何将 _source 反序列化为 Java 对象
            SearchResponse<ElasticsearchVectorDocument> response = client.search(searchRequest, ElasticsearchVectorDocument.class);

            // 4. 将搜索结果转换为 MemoryMessage 列表
            return response.hits().hits().stream()
                    .map(hit -> {
                        ElasticsearchVectorDocument doc = hit.source();
                        if (doc == null) return null;

                        MemoryMessage memoryMessage = new MemoryMessage();
                        memoryMessage.setContent(doc.getContent());
                        memoryMessage.setTag(doc.getTag());
                        // 将分数也存入 metadata
                        memoryMessage.setScore(hit.score() == null ? 0 : hit.score().floatValue());

                        return memoryMessage;
                    })
                    .filter(java.util.Objects::nonNull)
                    .collect(Collectors.toList());

        } catch (IOException e) {
            logger.error("Failed to execute kNN search on index [{}]", indexName, e);
            return new ArrayList<>();
        }
    }

    @Override
    public MemoryRecordCallBack record(List<Msg> messages) {
        AsyncTemplate.submitTask(() -> {
            ;
            compactAndSwapSummary(messages);
            compactAndSwapDaily(messages);
        });
        return new MemoryRecordCallBack();
    }

    @Override
    protected String previousSummaryMemory() throws Exception {
        Hit<ElasticsearchVectorDocument> latestSummaryHit = findLatestDocumentByTag(SUMMARY_TAG);
        // 1. 从 Elasticsearch 读取旧的主记忆
        String previousMemory = "";
        if (latestSummaryHit != null) {
            if (latestSummaryHit.source() != null) {
                previousMemory = latestSummaryHit.source().getContent();
            }
            summaryDocId = latestSummaryHit.id(); // **获取到 _id**
        }
        return previousMemory;
    }

    @Override
    protected List<AgentTool> updateSummaryTools() {
        UpdateSummaryForElasticsearchTool updateSummaryTool = new UpdateSummaryForElasticsearchTool(this);
        return List.of(updateSummaryTool);
    }

    @Override
    protected List<AgentTool> updateDailyTools() {
        UpdateDailyForElasticsearchTool updateSummaryTool = new UpdateDailyForElasticsearchTool(this);
        ReadDailyForElasticsearchTool readDailyForFileTool = new ReadDailyForElasticsearchTool(this);
        return List.of(updateSummaryTool, readDailyForFileTool);
    }

    /**
     * 根据特定标签检索最新的一个文档（Hit对象，包含_id）。
     */
    public Hit<ElasticsearchVectorDocument> findLatestDocumentByTag(String tag) {
        try {
            SearchResponse<ElasticsearchVectorDocument> response = client.search(s -> s
                            .index(indexName)
                            .query(q -> q
                                    .bool(b -> b
                                            .filter(
                                                    f -> f.term(t -> t.field("workspace_id").value(this.workspaceId))
                                            )
                                            .filter(f -> f.term(t -> t.field("tag").value(tag))
                                            )
                                    )
                            )
                            .size(1), // 只取一个
                    ElasticsearchVectorDocument.class
            );

            if (response.hits().hits().isEmpty()) {
                return null;
            }
            return response.hits().hits().get(0);

        } catch (IOException e) {
            logger.error("Failed to retrieve document by tag [{}] for workspace [{}].", tag, this.workspaceId, e);
            return null;
        }
    }

    /**
     * 关闭客户端连接。
     */
    @Override
    public void close() {
        try {
            if (this.client != null) {
                this.client._transport().close();
                logger.info("Elasticsearch client connection closed.");
            }
        } catch (IOException e) {
            logger.error("Error closing Elasticsearch client.", e);
        }
    }

    public ElasticsearchClient getClient() {
        return client;
    }

    public String getIndexName() {
        return indexName;
    }

    public MemSixElasticsearchConfig getElasticsearchMemSixConfig() {
        return memSixElasticsearchConfig;
    }

    public String getWorkspaceId() {
        return workspaceId;
    }

    public String getSummaryDocId() {
        return summaryDocId;
    }

    public Map<String, String> getDailyDocMap() {
        return dailyDocMap;
    }
}
