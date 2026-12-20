package org.github.gestalt.config;

import jdk.jfr.Recording;
import jdk.jfr.consumer.RecordedEvent;
import jdk.jfr.consumer.RecordingFile;
import org.github.gestalt.config.builder.GestaltBuilder;
import org.github.gestalt.config.exceptions.GestaltException;
import org.github.gestalt.config.jfr.builder.JfrModuleConfigBuilder;
import org.github.gestalt.config.jfr.observations.JfrObservationRecorder;
import org.github.gestalt.config.jfr.observations.ObservationMetricEvent;
import org.github.gestalt.config.source.MapConfigSourceBuilder;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Path;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class JfrMetricsIntegrationTest {

    @TempDir
    Path tempDir;

    @Test
    void submitsGestaltMetricsAsJfrEvents() throws Exception {
        Gestalt gestalt = new GestaltBuilder()
            .addSource(MapConfigSourceBuilder.builder().setCustomConfig(Map.of("app.name", "Gestalt")).build())
            .addModuleConfig(JfrModuleConfigBuilder.builder().build())
            .setObservationsRecorders(List.of(new JfrObservationRecorder()))
            .setObservationsEnabled(true)
            .build();
        gestalt.loadConfigs();
        assertEquals("Gestalt", gestalt.getConfig("app.name", String.class));

        Path recordingFile = tempDir.resolve("gestalt-metrics.jfr");
        try (Recording recording = new Recording()) {
            recording.enable(ObservationMetricEvent.class);
            recording.enable(JfrObservationRecorder.CONFIG_ACCESS_EVENT_NAME);
            recording.start();

            assertEquals("Gestalt", gestalt.getConfig("app.name", String.class));
            assertThrows(GestaltException.class, () -> gestalt.getConfig("missing.value", String.class));

            recording.stop();
            recording.dump(recordingFile);
        }

        List<RecordedEvent> events = RecordingFile.readAllEvents(recordingFile);
        List<RecordedEvent> metricEvents = events.stream()
            .filter(event -> ObservationMetricEvent.class.getName().equals(event.getEventType().getName()))
            .toList();
        List<RecordedEvent> accessEvents = events.stream()
            .filter(event -> JfrObservationRecorder.CONFIG_ACCESS_EVENT_NAME.equals(event.getEventType().getName()))
            .toList();
        assertEquals(2, metricEvents.size());
        assertEquals(1, accessEvents.size());

        RecordedEvent cacheHit = metricEvents.stream()
            .filter(event -> "cache.hit".equals(event.getString("metricName")))
            .findFirst()
            .orElseThrow();
        assertEquals("cache.hit", cacheHit.getString("metricName"));
        assertEquals(1.0, cacheHit.getDouble("count"));
        assertEquals(1.0, cacheHit.getDouble("cumulativeValue"));

        RecordedEvent missingCount = metricEvents.stream()
            .filter(event -> "get.config.missing".equals(event.getString("metricName")))
            .findFirst()
            .orElseThrow();
        assertEquals(1.0, missingCount.getDouble("count"));
        assertEquals("{optional=false}", missingCount.getString("tags"));

        RecordedEvent failedAccess = accessEvents.stream()
            .filter(event -> !event.getBoolean("success"))
            .findFirst()
            .orElseThrow();
        assertEquals(GestaltException.class.getCanonicalName(), failedAccess.getString("errorMessage"));
    }
}
