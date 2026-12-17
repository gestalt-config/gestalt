package org.github.gestalt.config.jfr.observations;

import jdk.jfr.Recording;
import jdk.jfr.consumer.RecordedEvent;
import jdk.jfr.consumer.RecordingFile;
import org.github.gestalt.config.entity.GestaltConfig;
import org.github.gestalt.config.jfr.builder.JfrModuleConfigBuilder;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Path;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;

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
    }
}
