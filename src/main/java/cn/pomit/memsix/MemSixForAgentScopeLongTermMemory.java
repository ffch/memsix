package cn.pomit.memsix;

import cn.pomit.memsix.config.MemSixConfig;
import cn.pomit.memsix.config.MemSixElasticsearchConfig;
import cn.pomit.memsix.config.MemSixFileConfig;
import cn.pomit.memsix.config.MemSixMysqlConfig;
import cn.pomit.memsix.enums.StoreMode;
import cn.pomit.memsix.memory.file.FileBasedMemLongTermMemory;
import cn.pomit.memsix.memory.mysql.MysqlBasedMemLongTermMemory;
import cn.pomit.memsix.memory.MemSixLongTermMemory;
import cn.pomit.memsix.memory.vector.ElasticsearchLongTermMemory;
import cn.pomit.memsix.message.MemoryMessage;
import io.agentscope.core.memory.LongTermMemory;
import io.agentscope.core.message.Msg;
import io.agentscope.core.message.TextBlock;
import reactor.core.publisher.Mono;

import java.util.List;

public class MemSixForAgentScopeLongTermMemory implements LongTermMemory {
    private MemSixLongTermMemory memSixLongTermMemory;

    private MemSixConfig config;

    public MemSixForAgentScopeLongTermMemory(MemSixConfig memSixConfig){
        this.config = memSixConfig;
        if(memSixConfig.getStoreMode() == StoreMode.FILE){
            if (memSixConfig instanceof MemSixFileConfig fileConfig) {
                this.memSixLongTermMemory = new FileBasedMemLongTermMemory(fileConfig);
            } else {
                throw new IllegalArgumentException("Expected FILE store mode");
            }
        } else if(memSixConfig.getStoreMode() == StoreMode.MYSQL){
            if (memSixConfig instanceof MemSixMysqlConfig mysqlConfig) {
                this.memSixLongTermMemory = new MysqlBasedMemLongTermMemory(mysqlConfig);
            } else {
                throw new IllegalArgumentException("Expected MYSQL store mode");
            }
        } else if(config.getStoreMode() == StoreMode.ELASTICSEARCH){
            if (config instanceof MemSixElasticsearchConfig elasticsearchMemSixConfig) {
                this.memSixLongTermMemory = new ElasticsearchLongTermMemory(elasticsearchMemSixConfig);
            } else {
                throw new IllegalArgumentException("Expected es store mode");
            }
        } else {
            throw new IllegalArgumentException("Unsupported store mode: " + memSixConfig.getStoreMode());
        }
    }

    @Override
    public Mono<Void> record(List<Msg> msgs) {
        return Mono.fromCallable(() -> memSixLongTermMemory.record(msgs))
                .then();
    }

    @Override
    public Mono<String> retrieve(Msg msg) {
        StringBuilder query = new StringBuilder();
        for (var block : msg.getContent()) {
            if (block instanceof TextBlock textBlock) {
                query.append(textBlock.getText()).append("\n");
            }
        }
        List<MemoryMessage> results = memSixLongTermMemory.retrieve(query.toString());
        return Mono.just(results.stream().map(MemoryMessage::getContent).reduce("", (a, b) -> a + "\n" + b));
    }
}
