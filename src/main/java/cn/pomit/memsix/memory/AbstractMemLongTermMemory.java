package cn.pomit.memsix.memory;

import cn.pomit.memsix.template.I18nTemplate;
import cn.pomit.memsix.template.StTemplate;
import cn.pomit.memsix.utils.TokenCounterUtil;
import com.alibaba.fastjson2.JSON;
import com.alibaba.fastjson2.JSONObject;
import cn.pomit.memsix.config.MemSixConfig;
import io.agentscope.core.ReActAgent;
import io.agentscope.core.message.*;
import io.agentscope.core.model.GenerateOptions;
import io.agentscope.core.model.OpenAIChatModel;
import io.agentscope.core.model.transport.*;
import io.agentscope.core.tool.AgentTool;
import io.agentscope.core.tool.Toolkit;
import lombok.extern.slf4j.Slf4j;
import org.apache.commons.lang3.StringUtils;

import java.io.IOException;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.*;
import java.util.stream.Collectors;

@Slf4j
public abstract class AbstractMemLongTermMemory implements MemSixLongTermMemory {
    private MemSixConfig memSixConfig;
    public static String SUMMARY_TAG = "summary";

    public AbstractMemLongTermMemory(MemSixConfig memSixConfig) {
        this.memSixConfig = memSixConfig;
    }
    public static int memoryCompactThreshold = 100000;

    public String compactAndSwapDaily(List<Msg> messages) {
        String time = LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss"));
        try {
            String sysPrompt = StTemplate.render(I18nTemplate.getTemplate(memSixConfig.getLanguageTag(), "dailyCompactSysPromptTemplate"), Map.of(
                    "current_time", time
            ));
            String historyFormattedStr = formatMsgsToStr(messages, memoryCompactThreshold);
            String userPrompt = StTemplate.render(I18nTemplate.getTemplate(memSixConfig.getLanguageTag(), "dailyCompactUserPromptTemplate"), Map.of(
                    "history_formatted_str", historyFormattedStr
            ));
            Toolkit toolkit = new Toolkit();
            updateDailyTools().forEach(toolkit::registerTool);
            ReActAgent agent = ReActAgent.builder()
                    .name(memSixConfig.getWorkspaceId() + "的天长期记忆助理")
                    .sysPrompt(sysPrompt)
                    .model(OpenAIChatModel.builder()
                            .apiKey(memSixConfig.getChatModelConfig().getApiKey())
                            .baseUrl(memSixConfig.getChatModelConfig().getBaseUrl())
                            .generateOptions(GenerateOptions.builder()
                                    .temperature(memSixConfig.getChatModelConfig().getTemperature())
                                    .additionalHeaders(memSixConfig.getChatModelConfig().getAdditionalHeaders() != null ?
                                            memSixConfig.getChatModelConfig().getAdditionalHeaders() : new HashMap<>())
                                    .build())
                            .stream(true)
                            .modelName(memSixConfig.getChatModelConfig().getModelName())
                            .build())
                    .maxIters(10)
                    .toolkit(toolkit)
                    .build();
            Msg response = agent.call(Msg.builder()
                    .textContent(userPrompt)
                    .build()).block();
            return response.getTextContent();
        } catch (Exception e) {
            log.error("记忆写数据库失败", e);
            return "";
        }
    }

    protected abstract String previousSummaryMemory() throws Exception;

    protected abstract List<AgentTool> updateSummaryTools();

    protected abstract List<AgentTool> updateDailyTools();

    public String compactAndSwapSummary(List<Msg> messages){
        String time = LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss"));
        try {
            String previousMemory = previousSummaryMemory();
            String historyFormattedStr = formatMsgsToStr(messages, memoryCompactThreshold);
            String sysPrompt = StTemplate.render(I18nTemplate.getTemplate(memSixConfig.getLanguageTag(), "summaryCompactSysPromptTemplate"), Map.of(
                    "current_time", time
            ));
            String userPrompt = "";
            if (StringUtils.isBlank(previousMemory)) {
                userPrompt = StTemplate.render(I18nTemplate.getTemplate(memSixConfig.getLanguageTag(), "summaryCompactUserPromptInitialTemplate"), Map.of(
                        "history_formatted_str", historyFormattedStr
                ));
            }else{
                userPrompt = StTemplate.render(I18nTemplate.getTemplate(memSixConfig.getLanguageTag(), "summaryCompactUserPromptUpdateTemplate"), Map.of(
                        "history_formatted_str", historyFormattedStr,
                        "previous_memory", previousMemory
                ));
            }
            Toolkit toolkit = new Toolkit();
            updateSummaryTools().forEach(toolkit::registerTool);
            ReActAgent agent = ReActAgent.builder()
                    .name(memSixConfig.getWorkspaceId() + "的长期记忆助理")
                    .sysPrompt(sysPrompt)
                    .model(OpenAIChatModel.builder()
                            .apiKey(memSixConfig.getChatModelConfig().getApiKey())
                            .baseUrl(memSixConfig.getChatModelConfig().getBaseUrl())
                            .generateOptions(GenerateOptions.builder()
                                    .temperature(memSixConfig.getChatModelConfig().getTemperature())
                                    .additionalHeaders(memSixConfig.getChatModelConfig().getAdditionalHeaders() != null ?
                                            memSixConfig.getChatModelConfig().getAdditionalHeaders() : new HashMap<>())
                                    .build())
                            .stream(true)
                            .modelName(memSixConfig.getChatModelConfig().getModelName())
                            .build())
                    .maxIters(10)
                    .toolkit(toolkit)
                    .build();
            Msg response = agent.call(Msg.builder()
                    .textContent(userPrompt)
                    .build()).block();
            return response.getTextContent();
        } catch (Exception e) {
            log.error("记忆写数据库失败", e);
            return "";
        }
    }

    /**
     * 将消息列表格式化为单个字符串，支持内存压缩。
     */
    public String formatMsgsToStr(List<Msg> messages, int memoryCompactThreshold) {
        if (messages == null || messages.isEmpty()) {
            return "";
        }

        List<String> formattedParts = new ArrayList<>();
        int totalTokenCount = 0;

        for (int i = messages.size() - 1; i >= 0; i--) {
            Msg message = messages.get(i);
            if ("long_term_memory".equalsIgnoreCase(message.getName())){
                continue;
            }
            AsMsgStat stat = statMessage(messages.get(i));
            String formattedContent = stat.format();
            int contentTokenCount = countStrToken(formattedContent);

            boolean isLatest = i == messages.size() - 1;
            if (!isLatest && totalTokenCount + contentTokenCount > memoryCompactThreshold) {
                log.info("Skipping older messages: adding {} tokens would exceed threshold {} (current: {})",
                        contentTokenCount, memoryCompactThreshold, totalTokenCount);
                // 使用 break 直接退出循环
                break;
            }

            if (isLatest && contentTokenCount > memoryCompactThreshold) {
                log.warn("Latest message alone ({} tokens) exceeds threshold {}, including it anyway.",
                        contentTokenCount, memoryCompactThreshold);
            }

            formattedParts.add(formattedContent);
            totalTokenCount += contentTokenCount;
        }

        Collections.reverse(formattedParts);
        return String.join("\n\n", formattedParts);
    }

    /**
     * [REFACTORED] 同步分析消息并生成块统计信息。
     * 此版本使用类型安全的 ContentBlock 对象。
     */
    public AsMsgStat statMessage(Msg message) {
        // CHANGED: 不再检查 `instanceof String`, 直接获取 ContentBlock 列表
        List<ContentBlock> contentBlocks = message.getContent();
        List<AsBlockStat> blocks = new ArrayList<>();

        for (ContentBlock block : contentBlocks) {
            AsBlockStat statBlock = null;

            // CHANGED: 使用 instanceof 进行类型检查，而不是检查 "type" 键
            if (block instanceof TextBlock b) {
                String text = b.getText();
                statBlock = AsBlockStat.forText("text", text, countStrToken(text));

            } else if (block instanceof ThinkingBlock b) {
                String thinking = b.getThinking();
                statBlock = AsBlockStat.forText("thinking", thinking, countStrToken(thinking));

            } else if (block instanceof ImageBlock b) { // Assume ImageBlock, AudioBlock, VideoBlock
                Source source = b.getSource();
                String url = "";
                int tokenCount;
                if (source instanceof URLSource urlSource) {
                    url = urlSource.getUrl();
                    tokenCount = url.isEmpty() ? 10 : countStrToken(url);
                }else{
                    Base64Source base64Source = (Base64Source) source;
                    String data = base64Source.getData();
                    tokenCount = data.isEmpty() ? 10 : data.length() / 4;
                }
                statBlock = AsBlockStat.forMedia("image", url, tokenCount);

            } else if (block instanceof ToolUseBlock b) {
                String toolName = b.getName();
                Object toolInput = b.getInput();
                String inputStr = JSON.toJSONString(toolInput);
                int count = countStrToken(toolName + inputStr);
                statBlock = AsBlockStat.forToolUse(toolName, inputStr, count);
            } else {
                log.warn("Unsupported block type {}, skipped.", block.getClass().getSimpleName());
            }

            if (statBlock != null) {
                blocks.add(statBlock);
            }
        }
        return new AsMsgStat(
                message.getName() != null ? message.getName() : message.getRole().name(), // Use .name() for enum
                message.getRole().name(),
                blocks,
                message.getTimestamp(),
                message.getMetadata()
        );
    }

    /**
     * 计算字符串中的 token 数量。
     */
    public Integer countStrToken(String text) {
        if (text == null || text.isEmpty()) {
            return 0;
        }

        return TokenCounterUtil.estimateTextTokens(text);
    }
    public record AsMsgStat(
            String name,
            String role,
            List<AsBlockStat> content,
            String timestamp,
            Map<String, Object> metadata
    ) {
        public int getTotalTokens() {
            return content.stream().mapToInt(AsBlockStat::tokenCount).sum();
        }

        public String format() {
            String formattedContent = content.stream()
                    .map(block -> block.format(false))
                    .filter(s -> s != null && !s.isEmpty())
                    .collect(Collectors.joining("\n"));

            return String.format(
                    "[%s] %s (%s):\n%s",
                    timestamp, name, role, formattedContent
            );
        }
    }

    public record AsBlockStat(
            String blockType,
            String text,
            int tokenCount,
            String mediaUrl,
            String toolName,
            String toolInput,
            String toolOutput
    ) {
        // 为方便使用，提供几个构造器重载
        public static AsBlockStat forText(String type, String text, int tokenCount) {
            return new AsBlockStat(type, text, tokenCount, null, null, null, null);
        }

        public static AsBlockStat forMedia(String type, String url, int tokenCount) {
            return new AsBlockStat(type, "", tokenCount, url, null, null, null);
        }

        public static AsBlockStat forToolUse(String toolName, String toolInput, int tokenCount) {
            return new AsBlockStat("tool_use", "", tokenCount, null, toolName, toolInput, null);
        }

        public static AsBlockStat forToolResult(String toolName, String toolOutput, int tokenCount) {
            return new AsBlockStat("tool_result", "", tokenCount, null, toolName, null, toolOutput);
        }

        // 格式化输出，类似于 Python 版本中的 format 方法
        public String format(boolean includeThinking) {
            return switch (blockType) {
                case "text" -> text;
                case "thinking" -> includeThinking ? String.format("[THINKING]\n%s\n[/THINKING]", text) : "";
                case "tool_use" -> String.format("[TOOL_USE] name=`%s` input=`%s`", toolName, toolInput);
                case "tool_result" -> String.format("[TOOL_RESULT] name=`%s` output=\n%s", toolName, toolOutput);
                case "image", "audio", "video" -> String.format("[%s] %s", blockType.toUpperCase(), mediaUrl);
                default -> "";
            };
        }
    }

    public List<Float> getEmbedding(String text) throws IOException {
        HttpTransport transport = HttpTransportFactory.getDefault();
        JSONObject requestBody = new JSONObject();
        requestBody.put("input", List.of(text));
        requestBody.put("model", memSixConfig.getEmbedModelConfig().getModelName());
        if (memSixConfig.getEmbedModelConfig().getDimensions() != null) {
            requestBody.put("dimensions", memSixConfig.getEmbedModelConfig().getDimensions());
        }
        Map<String, String> headers = new HashMap<>();
        headers.put("Authorization", "Bearer " + memSixConfig.getEmbedModelConfig().getApiKey());
        if (memSixConfig.getEmbedModelConfig().getAdditionalHeaders() != null){
            headers.putAll(memSixConfig.getEmbedModelConfig().getAdditionalHeaders());
        }
        String embedUrl = memSixConfig.getEmbedModelConfig().getBaseUrl();
        if (embedUrl.endsWith("/")) {
            embedUrl = embedUrl.substring(0, embedUrl.length() - 1);
        }
        if (!memSixConfig.getEmbedModelConfig().getEndpointPath().startsWith("/")) {
            embedUrl += "/";
        }
        embedUrl += memSixConfig.getEmbedModelConfig().getEndpointPath();
        HttpRequest request =
                HttpRequest.builder()
                        .url(embedUrl)
                        .method("POST")
                        .headers(headers)
                        .body(requestBody.toString())
                        .build();

        try {
            HttpResponse response = transport.execute(request);
            if (response.getStatusCode() != 200) {
                log.error("Failed to get embedding, status code: {}, response body: {}", response.getStatusCode(), response.getBody());
                return null;
            }
            JSONObject jsonResponse = JSONObject.parseObject(response.getBody());
            return jsonResponse.getJSONArray("data").getJSONObject(0).getJSONArray("embedding").toJavaList(Float.class);
        } catch (HttpTransportException e) {
            log.error("Error executing HTTP request", e);
            return null;
        }
    }

    // 3. 计算两个向量的余弦相似度
    public static double cosineSimilarity(List<Float> vecA, List<Float> vecB) {
        if (vecA == null || vecB == null || vecA.size() != vecB.size()) {
            return 0.0;
        }

        double dotProduct = 0.0;
        double normA = 0.0;
        double normB = 0.0;
        for (int i = 0; i < vecA.size(); i++) {
            dotProduct += vecA.get(i) * vecB.get(i);
            normA += vecA.get(i) * vecA.get(i);
            normB += vecB.get(i) * vecB.get(i);
        }

        if (normA == 0.0 || normB == 0.0) {
            return 0.0;
        }

        return dotProduct / (Math.sqrt(normA) * Math.sqrt(normB));
    }

}
