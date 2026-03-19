package cn.pomit.memsix.message;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class MemoryVectorMessage {
    private String content;
    private String tag;
    private String embeddings;
}
