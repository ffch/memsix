package cn.pomit.memsix.message;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class MemoryMessage {
    private String content;
    private String tag;
    private float score;
}
