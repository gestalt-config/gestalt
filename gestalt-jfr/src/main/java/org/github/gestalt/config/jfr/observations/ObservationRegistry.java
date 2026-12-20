package org.github.gestalt.config.jfr.observations;

import org.github.gestalt.config.tag.Tags;

import java.util.Collections;
import java.util.HashMap;
import java.util.Map;

/**
 * Registry to track observations using Double counters.
 * Maintains a thread-safe map of observation metrics.
 *
 * @author <a href="mailto:colin.redmond@outlook.com"> Colin Redmond </a> (c) 2025.
 */
public final class ObservationRegistry {
    private final Map<MetricKey, Double> observations = Collections.synchronizedMap(new HashMap<>());

    /**
     * Record an observation by incrementing its counter.
     *
     * @param metricName the full metric name (including prefix)
     * @param count the amount to increment
     */
    public void recordObservation(String metricName, double count) {
        recordObservation(metricName, count, Tags.of());
    }

    /**
     * Record an observation by metric name and tag set.
     *
     * @param metricName the full metric name
     * @param count the amount to increment
     * @param tags dimensions associated with the observation
     * @return the updated cumulative value
     */
    public double recordObservation(String metricName, double count, Tags tags) {
        MetricKey key = new MetricKey(metricName, tags == null ? Tags.of() : tags);
        synchronized (observations) {
            double value = observations.getOrDefault(key, 0.0) + count;
            observations.put(key, value);
            return value;
        }
    }

    /**
     * Get the current value of an observation.
     *
     * @param metricName the full metric name
     * @return the current value or 0 if not found
     */
    public double getValue(String metricName) {
        return getValue(metricName, Tags.of());
    }

    /**
     * Get the current value of an observation with a tag set.
     *
     * @param metricName the full metric name
     * @param tags dimensions associated with the observation
     * @return the current value or 0 if not found
     */
    public double getValue(String metricName, Tags tags) {
        Double value = observations.get(new MetricKey(metricName, tags == null ? Tags.of() : tags));
        return value != null ? value : 0.0;
    }

    /**
     * Get all observations as a map.
     *
     * @return a copy of the observations map
     */
    public Map<String, Double> getAllObservations() {
        Map<String, Double> result = new HashMap<>();
        synchronized (observations) {
            observations.forEach((key, value) ->
                result.put(key.metricName + (key.tags.getTags().isEmpty() ? "" : "|" + JfrObservationTags.format(key.tags)), value));
        }
        return result;
    }

    /**
     * Clear all observations.
     */
    public void clear() {
        observations.clear();
    }

    private static final class MetricKey {
        private final String metricName;
        private final Tags tags;

        private MetricKey(String metricName, Tags tags) {
            this.metricName = metricName;
            this.tags = Tags.of(tags.getTags());
        }

        @Override
        public boolean equals(Object other) {
            if (this == other) {
                return true;
            }
            if (!(other instanceof MetricKey)) {
                return false;
            }
            MetricKey that = (MetricKey) other;
            return metricName.equals(that.metricName) && tags.equals(that.tags);
        }

        @Override
        public int hashCode() {
            return 31 * metricName.hashCode() + tags.hashCode();
        }
    }
}
