package org.github.gestalt.config.jfr.observations;

import org.github.gestalt.config.tag.Tag;
import org.github.gestalt.config.tag.Tags;

import java.util.Comparator;
import java.util.stream.Collectors;

final class JfrObservationTags {
    private JfrObservationTags() {
    }

    static String format(Tags tags) {
        if (tags == null || tags.getTags().isEmpty()) {
            return "";
        }

        return tags.getTags().stream()
            .sorted(Comparator.comparing(Tag::getKey).thenComparing(Tag::getValue))
            .map(tag -> escape(tag.getKey()) + "=" + escape(tag.getValue()))
            .collect(Collectors.joining(",", "{", "}"));
    }

    private static String escape(String value) {
        return value.replace("\\", "\\\\")
            .replace(",", "\\,")
            .replace("=", "\\=")
            .replace("{", "\\{")
            .replace("}", "\\}");
    }
}
