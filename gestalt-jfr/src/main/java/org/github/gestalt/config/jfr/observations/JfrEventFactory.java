package org.github.gestalt.config.jfr.observations;

import jdk.jfr.AnnotationElement;
import jdk.jfr.Category;
import jdk.jfr.Description;
import jdk.jfr.Event;
import jdk.jfr.EventFactory;
import jdk.jfr.Label;
import jdk.jfr.Name;
import jdk.jfr.ValueDescriptor;

import java.util.List;

final class JfrEventFactory {
    static final String CONFIG_ACCESS_EVENT_NAME = "org.github.gestalt.config.jfr.GestaltConfigAccess";
    static final String OBSERVATION_EVENT_NAME = "org.github.gestalt.config.jfr.GestaltObservation";

    private static final String CONFIG_ACCESS_DESCRIPTION = "Configuration value retrieval from Gestalt";
    private static final String OBSERVATION_DESCRIPTION = "Timed Gestalt observation";

    private JfrEventFactory() {
    }

    static EventFactory configAccess(String label) {
        return create(CONFIG_ACCESS_EVENT_NAME, label, CONFIG_ACCESS_DESCRIPTION, "Gestalt", "Configuration",
            List.of(
                field(String.class, "path", "Path", "Configuration path being accessed"),
                field(String.class, "targetClass", "Class", "Target class type for deserialization"),
                field(boolean.class, "isOptional", "Is Optional", "Whether the configuration was accessed as optional"),
                field(String.class, "tags", "Tags", "Configuration tags applied to this access"),
                field(boolean.class, "success", "Success", "Whether the configuration retrieval was successful"),
                field(String.class, "errorMessage", "Error", "Exception type if the retrieval failed")
            ));
    }

    static EventFactory observation() {
        return create(OBSERVATION_EVENT_NAME, "Gestalt Observation", OBSERVATION_DESCRIPTION, "Gestalt", "Observation",
            List.of(
                field(String.class, "metricName", "Metric Name", "Name of the timed observation"),
                field(String.class, "tags", "Tags", "Tags associated with the observation"),
                field(boolean.class, "success", "Success", "Whether the observation completed successfully"),
                field(String.class, "errorMessage", "Error", "Exception type if the observation failed")
            ));
    }

    static Event newConfigAccessEvent(EventFactory factory, String path, String targetClass, boolean isOptional, String tags) {
        Event event = factory.newEvent();
        event.set(0, path);
        event.set(1, targetClass);
        event.set(2, isOptional);
        event.set(3, tags);
        event.set(4, true);
        event.set(5, "");
        event.begin();
        return event;
    }

    static Event newObservationEvent(EventFactory factory, String metricName, String tags) {
        Event event = factory.newEvent();
        event.set(0, metricName);
        event.set(1, tags);
        event.set(2, true);
        event.set(3, "");
        event.begin();
        return event;
    }

    static void completeConfigAccess(Event event, String tags, String error) {
        event.set(3, tags);
        event.set(4, error == null);
        event.set(5, error == null ? "" : error);
        event.commit();
    }

    static void completeObservation(Event event, String tags, String error) {
        event.set(1, tags);
        event.set(2, error == null);
        event.set(3, error == null ? "" : error);
        event.commit();
    }

    private static EventFactory create(String name, String label, String description, String category, String subcategory,
                                      List<ValueDescriptor> fields) {
        return EventFactory.create(
            List.of(
                new AnnotationElement(Name.class, name),
                new AnnotationElement(Label.class, label),
                new AnnotationElement(Description.class, description),
                new AnnotationElement(Category.class, new String[]{category, subcategory})
            ),
            fields
        );
    }

    private static ValueDescriptor field(Class<?> type, String name, String label, String description) {
        return new ValueDescriptor(type, name, List.of(
            new AnnotationElement(Label.class, label),
            new AnnotationElement(Description.class, description)
        ));
    }
}
