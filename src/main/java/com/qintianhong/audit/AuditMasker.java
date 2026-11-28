package com.qintianhong.audit;

import java.util.ArrayList;
import java.util.List;
import java.util.regex.Pattern;

/**
 * Masks sensitive fields inside a serialized argument/result payload.
 * Works on JSON style {@code "password":"..."} pairs and on query-string style {@code password=...}.
 */
public class AuditMasker {

    private record Rule(Pattern pattern, String replacement) {
    }

    private final List<Rule> rules;

    public AuditMasker(List<String> fields) {
        List<Rule> compiled = new ArrayList<>();
        if (fields != null) {
            for (String field : fields) {
                if (field == null || field.isBlank()) {
                    continue;
                }
                String quoted = Pattern.quote(field.trim());
                compiled.add(new Rule(
                        Pattern.compile("(\"" + quoted + "\"\\s*:\\s*)(\"[^\"]*\"|[^,}\\]]+)",
                                Pattern.CASE_INSENSITIVE),
                        "$1\"***\""));
                compiled.add(new Rule(
                        Pattern.compile("(\\b" + quoted + "\\s*=\\s*)([^&;\\s]+)",
                                Pattern.CASE_INSENSITIVE),
                        "$1***"));
            }
        }
        this.rules = List.copyOf(compiled);
    }

    public String mask(String payload) {
        if (payload == null || payload.isEmpty() || rules.isEmpty()) {
            return payload;
        }
        String masked = payload;
        for (Rule rule : rules) {
            masked = rule.pattern().matcher(masked).replaceAll(rule.replacement());
        }
        return masked;
    }
}
