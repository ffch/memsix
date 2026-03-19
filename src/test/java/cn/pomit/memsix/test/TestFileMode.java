package cn.pomit.memsix.test;

import cn.pomit.memsix.MemSixForAgentScopeLongTermMemory;
import cn.pomit.memsix.config.ChatModelConfig;
import cn.pomit.memsix.config.EmbedModelConfig;
import cn.pomit.memsix.config.MemSixConfig;
import io.agentscope.core.ReActAgent;
import io.agentscope.core.agent.user.UserAgent;
import io.agentscope.core.message.Msg;
import io.agentscope.core.model.GenerateOptions;
import io.agentscope.core.model.OpenAIChatModel;

import java.util.Map;

public class TestFileMode {

    public static void main(String[] args) throws Exception {
        Map<String, String> additionalHeaders = Map.of("xxx", "qwen3-max-preview");
        String llmModelName = "qwen3-max-preview";
        String llmBaseUrl = "https://xxx";
        String llmApiKey = "xxx";
        String embeddingModelName = "Qwen3-Embedding-0.6B";
        String embeddingBaseUrl = "https://xxx";
        String embeddingApiKey = "xxx";
        MemSixConfig memSixConfig = MemSixConfig.fileMode()
                .workDirectory("./memsix")
                .workspaceId("meimei_sunday")
                .chatModelConfig(ChatModelConfig.builder().apiKey(llmApiKey)
                        .baseUrl(llmBaseUrl)
                        .modelName(llmModelName)
                        .additionalHeaders(additionalHeaders)
                        .build())
                .enableVectorSearch(true)
                .embedModelConfig(EmbedModelConfig.builder()
                        .modelName(embeddingModelName)
                        .baseUrl(embeddingBaseUrl)
                        .apiKey(embeddingApiKey)
                        .additionalHeaders(additionalHeaders)
                        .build())
                .build();
        MemSixForAgentScopeLongTermMemory longTermMemory = new MemSixForAgentScopeLongTermMemory(memSixConfig);

        // 注册数据库更新工具
        ReActAgent agent = ReActAgent.builder()
                .name(memSixConfig.getWorkspaceId() + "的长期记忆助理")
                .sysPrompt("你是有帮助的AI助理。")
                .model(OpenAIChatModel.builder()
                        .apiKey(llmApiKey)
                        .baseUrl(llmBaseUrl)
                        .generateOptions(GenerateOptions.builder()
                                .temperature(0.7)
                                .additionalHeaders(additionalHeaders)
                                .build())
                        .stream(true)
                        .modelName(llmModelName)
                        .build())
                .maxIters(10)
                .longTermMemory(longTermMemory)
                .build();

        UserAgent userAgent = UserAgent.builder().name("User").build();

        Msg msg = null;
        while (true) {
            msg = userAgent.call(msg).block();
            if (msg.getTextContent().equals("exit")) {
                break;
            }
            msg = agent.call(msg).block();
        }
    }
}
