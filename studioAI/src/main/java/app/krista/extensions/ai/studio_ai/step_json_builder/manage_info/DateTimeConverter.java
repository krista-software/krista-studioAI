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

package app.krista.extensions.ai.studio_ai.step_json_builder.manage_info;

import app.krista.extensions.ai.studio_ai.utils.DateUtils;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.time.ZoneId;

import static app.krista.extensions.ai.studio_ai.constants.Constants.DEFAULT_ZONE;

/**
 * Utility class for converting date/time strings to timestamps.
 * Handles timezone-aware date parsing and conversion to Unix timestamps.
 */
public class DateTimeConverter {

    private static final Logger LOGGER = LoggerFactory.getLogger(DateTimeConverter.class);

    private ZoneId zoneId = DEFAULT_ZONE;

    /**
     * Set the timezone for date/time parsing.
     *
     * @param zoneId The timezone to use for parsing dates
     */
    public void setZoneId(ZoneId zoneId) {
        this.zoneId = zoneId != null ? zoneId : DEFAULT_ZONE;
        LOGGER.info("[DATE-CONVERSION] Timezone set to: {}", this.zoneId);
    }

    /**
     * Get the current timezone being used for date/time parsing.
     *
     * @return The current timezone
     */
    public ZoneId getZoneId() {
        return zoneId;
    }

    /**
     * Convert a date string in dd-MM-yyyy HH:mm:ss format to Unix timestamp.
     *
     * @param dateStr   the date string from LLM
     * @param fieldType the field type (Date, DateTime, Time)
     * @return Unix timestamp in milliseconds, or null if conversion fails
     */
    public Long convertDateStringToTimestamp(String dateStr, String fieldType) {
        if (dateStr == null || dateStr.isBlank()) {
            LOGGER.warn("[DATE-CONVERSION] Empty date string provided for field type '{}'", fieldType);
            return null;
        }

        LOGGER.info("[DATE-CONVERSION] Converting date string '{}' using timezone: {}", dateStr, zoneId);

        try {
            Long timestamp = DateUtils.parseToEpochMillis(dateStr, zoneId);
            if (timestamp != null) {
                LOGGER.info("[DATE-CONVERSION] DateUtils.parseToEpochMillis('{}', {}) → {}",
                        dateStr, zoneId, timestamp);
                return timestamp;
            } else {
                LOGGER.error("[DATE-CONVERSION] DateUtils.parseToEpochMillis returned NULL for: '{}' with timezone: {}",
                        dateStr, zoneId);
                return null;
            }
        } catch (Exception e) {
            LOGGER.error("[DATE-CONVERSION] Exception converting date string '{}' to timestamp: {}",
                    dateStr, e.getMessage(), e);
            return null;
        }
    }

    /**
     * Builds parent expression for DateRange or DateTimeRange fields.
     * Format: ({from:timestamp,to:timestamp})
     *
     * @param innerFields List of subfields from LLM (should contain "From" and "To")
     * @return Formatted DateRange expression, or empty string if invalid
     */
    public String buildDateRangeParentExpression(java.util.List<java.util.Map<String, Object>> innerFields) {
        LOGGER.debug("  buildDateRangeParentExpression: Processing {} innerFields",
                innerFields != null ? innerFields.size() : 0);

        if (innerFields == null || innerFields.isEmpty()) {
            LOGGER.warn("  buildDateRangeParentExpression: innerFields is null or empty - returning empty string");
            return "";
        }

        String fromValue = null;
        String toValue = null;

        // Extract "From" and "To" values from innerFields
        for (java.util.Map<String, Object> subField : innerFields) {
            String name = (String) subField.get("name");
            String fieldValue = (String) subField.get("fieldValue");

            if (name == null) {
                LOGGER.debug("  Skipping subfield with null name");
                continue;
            }

            if ("From".equalsIgnoreCase(name)) {
                fromValue = fieldValue;
                LOGGER.debug("  Found 'From' value: {}", fromValue);
            } else if ("To".equalsIgnoreCase(name)) {
                toValue = fieldValue;
                LOGGER.debug("  Found 'To' value: {}", toValue);
            }
        }

        // CRITICAL: If both from and to are null/empty, return empty string
        // This happens when creating an entity with no values specified
        boolean hasFromValue = fromValue != null && !fromValue.isEmpty();
        boolean hasToValue = toValue != null && !toValue.isEmpty();

        if (!hasFromValue && !hasToValue) {
            LOGGER.info("  Both 'from' and 'to' are null/empty - returning empty expression (no values provided)");
            return "";
        }

        // Build expression: ({from:timestamp,to:timestamp})
        // Convert date strings to timestamps
        String from = "0";
        String to = "0";

        if (hasFromValue) {
            LOGGER.info("[DATE-CONVERSION] Converting DateRange 'from' value: '{}'", fromValue);
            Long fromTimestamp = convertDateStringToTimestamp(fromValue, "DateTime");
            if (fromTimestamp != null) {
                from = String.valueOf(fromTimestamp);
                LOGGER.info("[DATE-CONVERSION] ✓ Converted 'from' → {}", from);
            } else {
                LOGGER.error("[DATE-CONVERSION] ✗ FAILED to convert 'from' value - using as-is: {}", fromValue);
                from = fromValue;
            }
        } else {
            LOGGER.debug("  'From' value is null/empty - using default: 0");
        }

        if (hasToValue) {
            LOGGER.info("[DATE-CONVERSION] Converting DateRange 'to' value: '{}'", toValue);
            Long toTimestamp = convertDateStringToTimestamp(toValue, "DateTime");
            if (toTimestamp != null) {
                to = String.valueOf(toTimestamp);
                LOGGER.info("[DATE-CONVERSION] ✓ Converted 'to' → {}", to);
            } else {
                LOGGER.error("[DATE-CONVERSION] ✗ FAILED to convert 'to' value - using as-is: {}", toValue);
                to = toValue;
            }
        } else {
            LOGGER.debug("  'To' value is null/empty - using default: 0");
        }

        String expression = "({from:" + from + ",to:" + to + "})";
        LOGGER.info("  ✓ Built DateRange parent expression: {}", expression);
        return expression;
    }
}

