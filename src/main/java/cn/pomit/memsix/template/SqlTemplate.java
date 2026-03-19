package cn.pomit.memsix.template;

public class SqlTemplate {
    public static String RETRIEVE_MEMORY_SQL = """
            SELECT content as content,
                    {tag}
                    MATCH(content) AGAINST('{tokens}') AS score
                    FROM {summaryTableName}
                    WHERE MATCH(content) AGAINST('{tokens}' IN BOOLEAN MODE) AND workspace_id = '{workspaceId}'
                    ORDER BY score DESC LIMIT {topK};
            """;

    public static String RETRIEVE_DAILY_MEMORY_SQL = """
            SELECT content as content,
                    tag as tag,
                    MATCH(content) AGAINST('{tokens}') AS score
                    FROM {dailyTableName}
                    WHERE MATCH(content) AGAINST('{tokens}' IN BOOLEAN MODE) AND workspace_id = '{workspaceId}'
                    ORDER BY score DESC LIMIT {topK};
            """;

    public static String RETRIEVE_MEMORY_VECTOR_SQL = """
            SELECT content as content, {tag} embeddings as embeddings
                    FROM {summaryTableName}
                    WHERE workspace_id = '{workspaceId}'
                    ORDER BY id DESC LIMIT 1000;
            """;

    public static String RETRIEVE_DAILY_MEMORY_VECTOR_SQL = """
            SELECT content as content, tag as tag, embeddings as embeddings
                    FROM {dailyTableName}
                    WHERE workspace_id = '{workspaceId}'
                    ORDER BY id DESC LIMIT 1000;
            """;


    public static String GET_SUMMARY_MEMORY_SQL = """
            SELECT content as content
                    FROM {summaryTableName}
                    WHERE workspace_id = '{workspaceId}' {tag}
                    LIMIT 1;
            """;

    public static String UPDATE_SUMMARY_MEMORY_SQL = """
            INSERT INTO {summaryTableName} (workspace_id {tagCol}, content, embeddings)
                    VALUES ('{workspaceId}' {tagValue}, '{content}', '{embeddings}')
            ON DUPLICATE KEY UPDATE
                    content = '{content}', embeddings = '{embeddings}'
            """;

    public static String GET_DAILY_MEMORY_SQL = """
            SELECT content as content
                    FROM {dailyTableName}
                    WHERE workspace_id = '{workspaceId}' {tag}
                    LIMIT 1;
            """;

    public static String UPDATE_DAILY_MEMORY_SQL = """
            INSERT INTO {dailyTableName} (workspace_id, tag, content, embeddings)
                    VALUES ('{workspaceId}', '{tag}', '{content}', '{embeddings}')
            ON DUPLICATE KEY UPDATE
                    content = '{content}', embeddings = '{embeddings}'
            """;
}
