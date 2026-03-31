package cn.pomit.memsix.enums;

public enum StoreMode {
    // 文件 MYSQL 向量库
    FILE("FILE", "基于文件的工作模式"),
    MYSQL("MYSQL", "基于MySQL数据库的工作模式"),
    ELASTICSEARCH("elasticsearch", "基于elasticsearch向量库的工作模式");

    private String name;
    private String description;

    StoreMode(String name, String description) {
        this.name = name;
        this.description = description;
    }

    public String getName() {
        return name;
    }

    public String getDescription() {
        return description;
    }

    public static StoreMode fromName(String name) {
        for (StoreMode mode : StoreMode.values()) {
            if (mode.getName().equalsIgnoreCase(name)) {
                return mode;
            }
        }
        throw new IllegalArgumentException("Unknown working mode: " + name);
    }
}
