package org.github.gestalt.config.jfr.observations;

import jdk.jfr.Recording;
import jdk.jfr.consumer.RecordedEvent;
import jdk.jfr.consumer.RecordingFile;
import org.github.gestalt.config.entity.GestaltConfig;
import org.github.gestalt.config.jfr.builder.JfrModuleConfigBuilder;
import org.github.gestalt.config.reflect.TypeCapture;
import org.github.gestalt.config.observations.ObservationRecord;
import org.github.gestalt.config.tag.Tags;
import org.github.gestalt.config.utils.GResultOf;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Path;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class JfrObservationRecorderTest {

    @TempDir
    Path tempDir;

    @Test
    void recordsMetricsInJfrRecording() throws Exception {
        GestaltConfig config = new GestaltConfig();
        config.registerModuleConfig(JfrModuleConfigBuilder.builder().build());

        JfrObservationRecorder recorder = new JfrObservationRecorder();
        recorder.applyConfig(config);

        Path recordingFile = tempDir.resolve("observations.jfr");
        try (Recording recording = new Recording()) {
            recording.enable(ObservationMetricEvent.class);
            recording.start();

            recorder.recordObservation("cache.hit", 2.0, null);
            recorder.recordObservation("cache.hit", 3.0, null);

            recording.stop();
            recording.dump(recordingFile);
        }

        List<RecordedEvent> events = RecordingFile.readAllEvents(recordingFile);
        assertEquals(2, events.size());

        assertEquals("cache.hit", events.get(0).getString("metricName"));
        assertEquals(2.0, events.get(0).getDouble("count"));
        assertEquals(2.0, events.get(0).getDouble("cumulativeValue"));

        assertEquals("cache.hit", events.get(1).getString("metricName"));
        assertEquals(3.0, events.get(1).getDouble("count"));
        assertEquals(5.0, events.get(1).getDouble("cumulativeValue"));
        assertEquals("", events.get(0).getString("tags"));
    }

    @Test
    void recordsTagsAsIndependentMetricDimensions() throws Exception {
        JfrObservationRecorder recorder = newRecorder(null, false, true);
        Path recordingFile = tempDir.resolve("tagged-observations.jfr");

        try (Recording recording = new Recording()) {
            recording.enable(ObservationMetricEvent.class);
            recording.start();

            recorder.recordObservation("get.config.missing", 1.0, Tags.of("optional", "false"));
            recorder.recordObservation("get.config.missing", 2.0, Tags.of("optional", "true"));

            recording.stop();
            recording.dump(recordingFile);
        }

        List<RecordedEvent> events = RecordingFile.readAllEvents(recordingFile);
        assertEquals(2, events.size());
        assertEquals("{optional=false}", events.get(0).getString("tags"));
        assertEquals(1.0, events.get(0).getDouble("cumulativeValue"));
        assertEquals("{optional=true}", events.get(1).getString("tags"));
        assertEquals(2.0, events.get(1).getDouble("cumulativeValue"));
    }

    @Test
    void recordsConfigurationFailuresAndUsesConfiguredEventLabel() throws Exception {
        JfrObservationRecorder recorder = newRecorder("Custom Config Access", true, true);
        Path recordingFile = tempDir.resolve("config-access.jfr");

        try (Recording recording = new Recording()) {
            recording.enable(JfrObservationRecorder.CONFIG_ACCESS_EVENT_NAME);
            recording.start();

            var marker = recorder.startGetConfig("database.host", TypeCapture.of(String.class),
                Tags.environment("test"), false);
            recorder.finalizeObservation(marker, Tags.of("exception", "IllegalStateException"));

            recording.stop();
            recording.dump(recordingFile);
        }

        List<RecordedEvent> events = RecordingFile.readAllEvents(recordingFile);
        assertEquals(1, events.size());
        RecordedEvent event = events.get(0);
        assertEquals("Custom Config Access", event.getEventType().getLabel());
        assertEquals("database.host", event.getString("path"));
        assertEquals("{environment=test,exception=IllegalStateException}", event.getString("tags"));
        assertEquals(false, event.getBoolean("success"));
        assertEquals("IllegalStateException", event.getString("errorMessage"));
        assertTrue(event.getDuration().toNanos() > 0);
    }

    @Test
    void usesDefaultConfigAndHandlesUnexpectedRecords() {
        JfrObservationRecorder recorder = new JfrObservationRecorder();
        recorder.applyConfig(new GestaltConfig());

        assertEquals("JfrObservationRecorder", recorder.recorderId());
        assertNotNull(recorder.getObservationRegistry());

        ObservationRecord marker = recorder.startGetConfig("path", null, null, true);
        assertTrue(marker instanceof JfrObservationRecord);
        assertEquals("config.get", marker.metric());

        assertDoesNotThrow(() -> recorder.finalizeObservation(() -> "other", Tags.of()));
        assertDoesNotThrow(() -> recorder.recordObservation(GResultOf.result("value"), "path",
            TypeCapture.of(String.class), Tags.of(), false));
    }

    @Test
    void coversRegistryAndRecordNullBranches() throws Exception {
        ObservationRegistry registry = new ObservationRegistry();
        assertEquals(0.0, registry.getValue("missing"));
        assertEquals(0.0, registry.getValue("missing", null));

        assertEquals(2.5, registry.recordObservation("metric", 2.5, null));
        assertEquals(2.5, registry.getValue("metric"));
        assertEquals(2.5, registry.recordObservation("metric", 0.0, null));
        assertEquals(2.5, registry.getAllObservations().get("metric"));

        registry.recordObservation("tagged", 1.0, Tags.of("region", "west"));
        assertEquals(1.0, registry.getValue("tagged", Tags.of("region", "west")));
        assertFalse(registry.getAllObservations().isEmpty());
        registry.clear();
        assertEquals(0.0, registry.getValue("metric"));

        JfrObservationRecord record = new JfrObservationRecord("test", JfrEventFactory.newObservationEvent(
            JfrEventFactory.observation(), "test", ""), false, null);
        assertEquals("test", record.metric());
        assertNotNull(record.getEvent());
        record.complete(null, false);

        JfrObservationRecord taggedRecord = new JfrObservationRecord("test", JfrEventFactory.newObservationEvent(
            JfrEventFactory.observation(), "test", ""), false, Tags.of("initial", "tag"));
        taggedRecord.complete(Tags.of("exception", "IllegalStateException", "final", "tag"), true);
    }

    @Test
    void escapesTagValuesAndFormatsEmptyTags() throws Exception {
        assertEquals("", JfrObservationTags.format(null));
        assertEquals("", JfrObservationTags.format(Tags.of()));
        assertEquals("{comma=value\\,,equals=value\\=,key\\{brace\\}=slash\\\\path}",
            JfrObservationTags.format(Tags.of("key{brace}", "slash\\path", "comma", "value,", "equals", "value=")));
    }

    @Test
    void recordsTimedObservationsWithTheirOwnMetricName() throws Exception {
        JfrObservationRecorder recorder = newRecorder(null, false, true);
        Path recordingFile = tempDir.resolve("timed-observation.jfr");

        try (Recording recording = new Recording()) {
            recording.enable(JfrObservationRecorder.OBSERVATION_EVENT_NAME);
            recording.start();

            var marker = recorder.startObservation("reload", Tags.of("source", "test"));
            recorder.finalizeObservation(marker, Tags.of());

            recording.stop();
            recording.dump(recordingFile);
        }

        List<RecordedEvent> events = RecordingFile.readAllEvents(recordingFile);
        assertEquals(1, events.size());
        RecordedEvent event = events.get(0);
        assertEquals("Gestalt Observation", event.getEventType().getLabel());
        assertEquals("reload", event.getString("metricName"));
        assertEquals("{source=test}", event.getString("tags"));
        assertEquals(true, event.getBoolean("success"));
    }


    private JfrObservationRecorder newRecorder(String label, boolean includePath, boolean includeTags) {
        GestaltConfig config = new GestaltConfig();
        JfrModuleConfigBuilder builder = JfrModuleConfigBuilder.builder();
        if (label != null) {
            builder.setEventLabel(label);
        }
        builder.setIncludePath(includePath).setIncludeTags(includeTags);
        config.registerModuleConfig(builder.build());

        JfrObservationRecorder recorder = new JfrObservationRecorder();
        recorder.applyConfig(config);
        return recorder;
    }
}
