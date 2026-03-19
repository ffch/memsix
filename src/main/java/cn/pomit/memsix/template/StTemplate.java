package cn.pomit.memsix.template;

import org.springframework.util.Assert;
import org.stringtemplate.v4.ST;

import java.util.Map;

public class StTemplate {
    public static final char DEFAULT_START_DELIMITER = '{';
    public static final char DEFAULT_END_DELIMITER = '}';

    public static String render(String template, Map<String, Object> variables) {
        Assert.hasText(template, "template cannot be null or empty");
        Assert.notNull(variables, "variables cannot be null");
        Assert.noNullElements(variables.keySet(), "variables keys cannot be null");

        ST st = new ST(template, DEFAULT_START_DELIMITER, DEFAULT_END_DELIMITER);
        for (Map.Entry<String, Object> entry : variables.entrySet()) {
            st.add(entry.getKey(), entry.getValue());
        }
        return st.render();
    }
}
