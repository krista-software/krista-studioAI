/*
 * Studioai Extension for Krista
 * Copyright (C) 2025 Krista Software
 *
 * This program is free software: you can redistribute it and/or modify
 * it under the terms of the GNU General Public License as published by
 * the Free Software Foundation, either version 3 of the License, or
 * (at your option) any later version.
 *
 * This program is distributed in the hope that it will be useful,
 * but WITHOUT ANY WARRANTY; without even the implied warranty of
 * MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE.  See the
 * GNU General Public License for more details.
 *
 * You should have received a copy of the GNU General Public License
 * along with this program.  If not, see <https://www.gnu.org/licenses/>.
 */

package app.krista.extensions.ai.studio_ai.service;

import app.krista.common.monitoring.TelemetryAccess;
import io.opentelemetry.api.common.Attributes;
import io.opentelemetry.api.logs.Severity;

import java.time.Instant;

/**
 * Service to handle telemetry operations with standardized parameters
 */
public class TelemetryService {

    private final TelemetryAccess telemetryAccess;
    private static volatile TelemetryService instance;

    public TelemetryService(TelemetryAccess telemetryAccess) {

        this.telemetryAccess = telemetryAccess;
    }

    /**
     * Record a counter metric with attributes
     */
    public void recordCounter(String metricName, String description, String unit, long counterValue, Attributes attributes) {
        telemetryAccess.getMeter()
                .counterBuilder(metricName)
                .setDescription(description)
                .setUnit(unit)
                .build()
                .add(counterValue, attributes);
    }

    /**
     * Record a log with attributes
     */
    public void recordLog(String logName, Severity severity, String body, Attributes attributes) {
        telemetryAccess.getOtelSdk()
                .getLogsBridge()
                .get(logName)
                .logRecordBuilder()
                .setSeverity(severity)
                .setAllAttributes(attributes)
                .setTimestamp(Instant.now())
                .setBody(body)
                .emit();
    }

    /**
     * Record a histogram metric with attributes.
     * Histograms are used for measuring distributions of values, such as request latencies.
     *
     * @param metricName the name of the histogram metric
     * @param description a description of what the metric measures
     * @param unit the unit of measurement (e.g., "ms" for milliseconds)
     * @param value the value to record
     * @param attributes additional attributes to attach to the metric
     */
    public void recordHistogram(String metricName, String description, String unit, long value, Attributes attributes) {
        telemetryAccess.getMeter()
                .histogramBuilder(metricName)
                .setDescription(description)
                .setUnit(unit)
                .ofLongs()
                .build()
                .record(value, attributes);
    }

    /**
     * Record a gauge metric with attributes.
     * Gauges are used for measuring current values that can go up or down, such as pool sizes.
     *
     * @param metricName the name of the gauge metric
     * @param description a description of what the metric measures
     * @param unit the unit of measurement
     * @param value the current value to record
     * @param attributes additional attributes to attach to the metric
     */
    public void recordGauge(String metricName, String description, String unit, double value, Attributes attributes) {
        telemetryAccess.getMeter()
                .gaugeBuilder(metricName)
                .setDescription(description)
                .setUnit(unit)
                .build()
                .set(value, attributes);
    }

    /**
     * Record a gauge metric with a long value.
     *
     * @param metricName the name of the gauge metric
     * @param description a description of what the metric measures
     * @param unit the unit of measurement
     * @param value the current value to record
     * @param attributes additional attributes to attach to the metric
     */
    public void recordGaugeLong(String metricName, String description, String unit, long value, Attributes attributes) {
        telemetryAccess.getMeter()
                .gaugeBuilder(metricName)
                .setDescription(description)
                .setUnit(unit)
                .ofLongs()
                .build()
                .set(value, attributes);
    }

    /**
     * Get singleton instance
     */
    public static TelemetryService getInstance() {

        if (instance == null) {
            synchronized (TelemetryService.class) {

                if (instance == null) {
                    instance = new TelemetryService(TelemetryAccess.getInstance());
                }
            }
        }
        return instance;
    }

}