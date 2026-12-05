package com.najda.notification.service;

import org.springframework.stereotype.Component;

import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Remplace les variables {nom} d'un modele par les valeurs de l'evenement ("?" si la valeur manque). */
@Component
public class TemplateRenderer {

    private static final Pattern VARIABLE = Pattern.compile("\\{(\\w+)}");

    public String render(String template, Map<String, String> values) {
        if (template == null) {
            return "";
        }
        Matcher m = VARIABLE.matcher(template);
        StringBuilder out = new StringBuilder();
        while (m.find()) {
            String value = values.get(m.group(1));
            m.appendReplacement(out, Matcher.quoteReplacement(value == null || value.isBlank() ? "?" : value));
        }
        m.appendTail(out);
        return out.toString();
    }
}
