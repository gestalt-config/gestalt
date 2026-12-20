package org.github.gestalt.config.jfr.observations;

import jdk.jfr.Event;
import org.github.gestalt.config.observations.ObservationRecord;
import org.github.gestalt.config.tag.Tag;
import org.github.gestalt.config.tag.Tags;

/**
 * JFR implementation of ObservationRecord.
 * Holds the state of a timed JFR observation.
 *
 * @author <a href="mailto:colin.redmond@outlook.com"> Colin Redmond </a> (c) 2025.
 */
public final class JfrObservationRecord implements ObservationRecord {

    private final String metricName;
    private final Event event;
    private final boolean configAccess;
    private final Tags tags;

    JfrObservationRecord(String metricName, Event event, boolean configAccess, Tags tags) {
        this.metricName = metricName;
        this.event = event;
        this.configAccess = configAccess;
        this.tags = tags == null ? Tags.of() : tags;
    }

    @Override
    public String metric() {
        return metricName;
    }

    public Event getEvent() {
        return event;
    }

    public void complete(Tags finalTags, boolean includeTags) {
        String combinedTags;
        String error = null;
        if (finalTags != null) {
            error = finalTags.getTags().stream().filter(tag -> "exception".equals(tag.getKey()))
                .findFirst()
                .map(Tag::getValue)
                .orElse(null);
        }

        combinedTags = includeTags ?
            JfrObservationTags.format(Tags.of(tags, finalTags == null ? Tags.of() : finalTags)) : "";

        if (configAccess) {
            JfrEventFactory.completeConfigAccess(event, combinedTags, error);
        } else {
            JfrEventFactory.completeObservation(event, combinedTags, error);
        }
    }
}
