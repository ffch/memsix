package cn.pomit.memsix.memory;

import cn.pomit.memsix.message.MemoryRecordCallBack;
import cn.pomit.memsix.message.MemoryMessage;
import io.agentscope.core.message.Msg;

import java.util.List;

public interface MemSixLongTermMemory extends AutoCloseable{

    List<MemoryMessage> retrieve(String query);

    MemoryRecordCallBack record(List<Msg> messages);
}
