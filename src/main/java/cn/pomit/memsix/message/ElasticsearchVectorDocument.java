package cn.pomit.memsix.message;

import com.fasterxml.jackson.annotation.JsonProperty;
import lombok.Data;

import java.util.List;
import java.util.Map;

@Data
public class ElasticsearchVectorDocument {
    @JsonProperty("vector_id")
    private String vectorId;

    @JsonProperty("content")
    private String content;

    @JsonProperty("tag")
    private String tag;

    @JsonProperty("workspace_id")
    private String workspaceId;

    @JsonProperty("vector")
    private List<Float> vector;

    @JsonProperty("metadata")
    private Map<String, Object> metadata;
}
