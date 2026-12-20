package org.github.gestalt.config.jfr.observations;

import jdk.jfr.Event;
import jdk.jfr.EventFactory;
import org.github.gestalt.config.entity.GestaltConfig;
import org.github.gestalt.config.jfr.builder.JfrModuleConfigBuilder;
import org.github.gestalt.config.jfr.config.JfrModuleConfig;
import org.github.gestalt.config.observations.ObservationRecord;
import org.github.gestalt.config.observations.ObservationRecorder;
import org.github.gestalt.config.reflect.TypeCapture;
import org.github.gestalt.config.tag.Tags;
import org.github.gestalt.config.utils.GResultOf;

/**
 * Java Flight Recorder (JFR) implementation of the ObservationRecorder.
 * Records configuration access, timed observations, and metrics to JFR.
 *
 * @author <a href="mailto:colin.redmond@outlook.com"> Colin Redmond </a> (c) 2025.
 */
public final class JfrObservationRecorder implements ObservationRecorder {
    private static final System.Logger logger = System.getLogger(JfrObservationRecorder.class.getName());
    public static final String CONFIG_ACCESS_EVENT_NAME = JfrEventFactory.CONFIG_ACCESS_EVENT_NAME;
    public static final String OBSERVATION_EVENT_NAME = JfrEventFactory.OBSERVATION_EVENT_NAME;

    private JfrModuleConfig jfrModuleConfig;
    private ObservationRegistry observationRegistry;
    private EventFactory configAccessEventFactory;
    private EventFactory observationEventFactory;

    @Override
    public String recorderId() {
        return "JfrObservationRecorder";
    }

    public ObservationRegistry getObservationRegistry() {
        return observationRegistry;
    }

    @Override
    public void applyConfig(GestaltConfig config) {
        jfrModuleConfig = config.getModuleConfig(JfrModuleConfig.class);
        if (jfrModuleConfig == null) {
            jfrModuleConfig = JfrModuleConfigBuilder.builder().build();
            logger.log(System.Logger.Level.INFO, "JFR module config not provided, using defaults");
        }
        observationRegistry = new ObservationRegistry();
        configAccessEventFactory = JfrEventFactory.configAccess(jfrModuleConfig.getEventLabel());
        observationEventFactory = JfrEventFactory.observation();
    }

    @Override
    public <T> ObservationRecord startGetConfig(String path, TypeCapture<T> klass, Tags tags, boolean isOptional) {
        String className = klass != null ? klass.getRawType().getSimpleName() : "Unknown";

        String finalPath = path;
        if (!jfrModuleConfig.isIncludePath()) {
            finalPath = null;
        }

        String finalClassName = className;
        if (!jfrModuleConfig.isIncludeClass()) {
            finalClassName = null;
        }

        boolean finalIsOptional = isOptional;
        if (!jfrModuleConfig.isIncludeOptional()) {
            finalIsOptional = false;
        }

        Tags finalTags = tags;
        if (!jfrModuleConfig.isIncludeTags()) {
            finalTags = Tags.of();
        }

        Event event = JfrEventFactory.newConfigAccessEvent(
            configAccessEventFactory, finalPath, finalClassName, finalIsOptional, JfrObservationTags.format(finalTags));
        return new JfrObservationRecord("config.get", event, true, finalTags);
    }

    @Override
    public ObservationRecord startObservation(String metric, Tags tags) {
        Tags finalTags = tags;
        if (!jfrModuleConfig.isIncludeTags()) {
            finalTags = Tags.of();
        }

        Event event = JfrEventFactory.newObservationEvent(
            observationEventFactory, metric, JfrObservationTags.format(finalTags));
        return new JfrObservationRecord(metric, event, false, finalTags);
    }

    @Override
    public void finalizeObservation(ObservationRecord marker, Tags tags) {
        if (marker instanceof JfrObservationRecord) {
            JfrObservationRecord jfrRecord = (JfrObservationRecord) marker;
            jfrRecord.complete(tags, jfrModuleConfig.isIncludeTags());
        } else {
            logger.log(System.Logger.Level.WARNING, "wrong observation record received");
        }
    }

    @Override
    public void recordObservation(String observation, double count, Tags tags) {
        // Log observation metric as JFR event
        ObservationMetricEvent event = new ObservationMetricEvent();
        event.metricName = observation;
        event.count = count;
        event.tags = JfrObservationTags.format(tags);
        event.cumulativeValue = observationRegistry.recordObservation(observation, count, tags);
        event.commit();
    }

    @Override
    public <T> void recordObservation(GResultOf<T> results, String path, TypeCapture<T> klass, Tags tags, boolean isOptional) {
        // Not recording direct observation results in JFR
    }
}
