package cn.pomit.memsix.enums;

public enum LanguageTag {
    ZH_CN("zh", "中文"),
    EN_US("en", "英文");

    private final String code;
    private final String description;

    LanguageTag(String code, String description) {
        this.code = code;
        this.description = description;
    }

    public String getCode() {
        return code;
    }

    public String getDescription() {
        return description;
    }
}
