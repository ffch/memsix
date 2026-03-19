package cn.pomit.memsix.template;

import cn.pomit.memsix.enums.LanguageTag;
import lombok.extern.slf4j.Slf4j;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.Map;

@Slf4j
public class I18nTemplate {
    private static Map<LanguageTag, Map<String, String>> templates = Map.of(
            LanguageTag.ZH_CN, Map.of(
                    "updateSummaryToolName", "更新摘要工具",
                    "updateSummaryToolDesc", "用于根据新的信息更新结构化摘要。输入是现有摘要的markdown文件。",
                    "fileCompactTemplate", getTemplateFromFile(LanguageTag.ZH_CN, "file_compact_template"),
                        "readDateFileToolName", "日期文件内容",
                        "readDateFileToolDesc", "读取与特定日期相关的持久化记忆内容。输入是日期（YYYY-MM-DD），输出是对应日期的markdown文件内容，如果文件不存在则返回空字符串。",
                        "writeDateFileToolName", "日期文件写入",
                        "writeDateFileToolDesc", "将持久化记忆内容写入与特定日期相关的文件。输入包括日期（YYYY-MM-DD）和markdown格式的内容。更新或创建对应日期的文件。",
                    "fileDailyCompactTemplate", getTemplateFromFile(LanguageTag.ZH_CN, "file_daily_compact_template")
            ),
            LanguageTag.EN_US, Map.of(
                    "updateSummaryToolName", "Update Summary Tool",
                    "updateSummaryToolDesc", "Used to update the structured summary based on new information. The input is a markdown file of the existing summary.",
                    "fileCompactTemplate", getTemplateFromFile(LanguageTag.EN_US, "file_compact_template"),
                        "readDateFileToolName", "Read Date File Content",
                        "readDateFileToolDesc", "Read the content of persistent memory related to a specific date. The input is a date (YYYY-MM-DD), and the output is the content of the corresponding markdown file for that date. If the file does not exist, return an empty string.",
                        "writeDateFileToolName", "Write Date File",
                        "writeDateFileToolDesc", "Write persistent memory content to a file related to a specific date. The input includes a date (YYYY-MM-DD) and content in markdown format. Update or create the corresponding file for that date.",
                    "fileDailyCompactTemplate", getTemplateFromFile(LanguageTag.EN_US, "file_daily_compact_template")
            )
    );

    public static String getTemplate(LanguageTag language, String templateKey) {
        Map<String, String> languageTemplates = templates.get(language);
        if (languageTemplates == null) {
            throw new IllegalArgumentException("Unsupported language: " + language);
        }
        String template = languageTemplates.get(templateKey);
        if (template == null) {
            throw new IllegalArgumentException("Template key not found: " + templateKey);
        }
        return template;
    }

    /**
     * 从resources/prompts/目录下的文件中获取模板内容，文件命名规则为{language}/{templateKey}.txt
     * @param language
     * @param templateFileKey
     * @return
     */
    private static String getTemplateFromFile(LanguageTag language, String templateFileKey) {
        String filePath = String.format("/prompts/%s/%s.txt", language.getCode(), templateFileKey);
        try (InputStream inputStream = I18nTemplate.class.getResourceAsStream(filePath)) {
            if (inputStream == null) {
                log.error("Template file not found at path: {}", filePath);
                throw new RuntimeException("Template file not found at path: " + filePath);
            }
            // 直接将输入流的所有字节读入字节数组
            byte[] allBytes = inputStream.readAllBytes(); // Java 9+
            // 使用UTF-8编码将字节数组转换为字符串
            return new String(allBytes, StandardCharsets.UTF_8);
        } catch (IOException e) {
            log.error("Failed to read template file: {}. Error: {}", filePath, e.getMessage());
            throw new RuntimeException("Failed to read template file: " + filePath, e);
        }
    }
}
