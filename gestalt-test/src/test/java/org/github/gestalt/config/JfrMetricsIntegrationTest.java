package org.github.gestalt.config;

import jdk.jfr.Recording;
import jdk.jfr.consumer.RecordedEvent;
import jdk.jfr.consumer.RecordingFile;
import org.github.gestalt.config.builder.GestaltBuilder;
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
            recording.start();

            assertEquals("Gestalt", gestalt.getConfig("app.name", String.class));

            recording.stop();
            recording.dump(recordingFile);
        }

        List<RecordedEvent> events = RecordingFile.readAllEvents(recordingFile);
        assertEquals(1, events.size());

        RecordedEvent cacheHit = events.get(0);
        assertEquals("cache.hit", cacheHit.getString("metricName"));
        assertEquals(1.0, cacheHit.getDouble("count"));
        assertEquals(1.0, cacheHit.getDouble("cumulativeValue"));
    }
}
