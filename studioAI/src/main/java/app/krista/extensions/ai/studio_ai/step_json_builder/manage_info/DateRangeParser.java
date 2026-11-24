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

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.time.ZoneId;
import java.util.Map;

/**
 * Utility class for parsing DateRange/DateTimeRange JSON values and converting to timestamps.
 * Provides centralized logic to avoid code duplication across multiple classes.
 * 
 * <p>This class handles JSON strings in the format: {"from":"dd-MM-yyyy HH:mm:ss","to":"dd-MM-yyyy HH:mm:ss"}
 * and converts the date strings to epoch millisecond timestamps.</p>
 * 
 * <p><b>Design Rationale:</b> The LLM returns DateRange/DateTimeRange values in different formats
 * depending on context (fieldValue JSON string vs innerFieldType array). This utility provides
 * a single source of truth for parsing the JSON string format, eliminating ~80% code duplication
 * across ComplexFieldSubFieldBuilder, ExpressionFormatUtils, and MultiFieldSubFieldValueProcessor.</p>
 */
public class DateRangeParser {
    
    private static final Logger LOGGER = LoggerFactory.getLogger(DateRangeParser.class);
    private static final ZoneId DEFAULT_ZONE = ZoneId.systemDefault();
    
    /**
     * Result object containing parsed and converted DateRange/DateTimeRange values.
     */
    public static class DateRangeResult {
        private final Long fromTimestamp;
        private final Long toTimestamp;
        private final String fromValue;
        private final String toValue;
        private final boolean hasFromValue;
        private final boolean hasToValue;
        
        public DateRangeResult(Long fromTimestamp, Long toTimestamp, 
                              String fromValue, String toValue,
                              boolean hasFromValue, boolean hasToValue) {
            this.fromTimestamp = fromTimestamp;
            this.toTimestamp = toTimestamp;
            this.fromValue = fromValue;
            this.toValue = toValue;
            this.hasFromValue = hasFromValue;
            this.hasToValue = hasToValue;
        }
        
        public Long getFromTimestamp() { return fromTimestamp; }
        public Long getToTimestamp() { return toTimestamp; }
        public String getFromValue() { return fromValue; }
        public String getToValue() { return toValue; }
        public boolean hasFromValue() { return hasFromValue; }
        public boolean hasToValue() { return hasToValue; }
        
        /**
         * Returns "from" timestamp as string, or "0" if null.
         */
        public String getFromTimestampAsString() {
            return fromTimestamp != null ? String.valueOf(fromTimestamp) : "0";
        }
        
        /**
         * Returns "to" timestamp as string, or "0" if null.
         */
        public String getToTimestampAsString() {
            return toTimestamp != null ? String.valueOf(toTimestamp) : "0";
        }
    }
    
    /**
     * Parses DateRange/DateTimeRange JSON string and converts date values to epoch millisecond timestamps.
     *
     * <p><b>Input Format:</b> JSON string like {"from":"15-02-2026 09:00:00","to":"16-02-2026 17:00:00"}</p>
     * <p><b>Output:</b> DateRangeResult containing parsed timestamps and original values</p>
     *
     * @param jsonValue The JSON string containing from/to date values
     * @param optionsSettings Options settings map containing timezone (key: "KristaTimeZone"), can be null
     * @return DateRangeResult with parsed timestamps, or result with null timestamps if parsing fails
     */
    @SuppressWarnings("unchecked")
    public static DateRangeResult parseAndConvertToTimestamps(String jsonValue, Map<String, Object> optionsSettings) {
        if (jsonValue == null || jsonValue.trim().isEmpty()) {
            LOGGER.debug("[DATE-RANGE-PARSER] Empty JSON value");
            return new DateRangeResult(null, null, null, null, false, false);
        }
        
        try {
            // Extract timezone from optionsSettings
            ZoneId zoneId = extractZoneId(optionsSettings);
            
            // Parse JSON string
            com.google.gson.Gson gson = new com.google.gson.Gson();
            Map<String, Object> parsedValue = gson.fromJson(jsonValue, Map.class);
            
            if (parsedValue == null || parsedValue.isEmpty()) {
                LOGGER.warn("[DATE-RANGE-PARSER] Parsed JSON resulted in empty map");
                return new DateRangeResult(null, null, null, null, false, false);
            }
            
            // Extract from and to values
            String fromValue = parsedValue.get("from") != null ? parsedValue.get("from").toString() : null;
            String toValue = parsedValue.get("to") != null ? parsedValue.get("to").toString() : null;
            
            boolean hasFromValue = fromValue != null && !fromValue.isEmpty();
            boolean hasToValue = toValue != null && !toValue.isEmpty();
            
            LOGGER.debug("[DATE-RANGE-PARSER] Extracted from='{}', to='{}'", fromValue, toValue);
            
            // Convert to timestamps
            Long fromTimestamp = null;
            Long toTimestamp = null;
            
            if (hasFromValue) {
                LOGGER.info("[DATE-RANGE-PARSER] Converting 'from' value: '{}' with timezone: {}", fromValue, zoneId);
                fromTimestamp = app.krista.extensions.ai.studio_ai.utils.DateUtils.parseToEpochMillis(fromValue, zoneId);
                if (fromTimestamp != null) {
                    LOGGER.info("[DATE-RANGE-PARSER] ✓ Converted 'from' → {}", fromTimestamp);
                } else {
                    LOGGER.error("[DATE-RANGE-PARSER] ✗ FAILED to convert 'from' value: {}", fromValue);
                }
            }
            
            if (hasToValue) {
                LOGGER.info("[DATE-RANGE-PARSER] Converting 'to' value: '{}' with timezone: {}", toValue, zoneId);
                toTimestamp = app.krista.extensions.ai.studio_ai.utils.DateUtils.parseToEpochMillis(toValue, zoneId);
                if (toTimestamp != null) {
                    LOGGER.info("[DATE-RANGE-PARSER] ✓ Converted 'to' → {}", toTimestamp);
                } else {
                    LOGGER.error("[DATE-RANGE-PARSER] ✗ FAILED to convert 'to' value: {}", toValue);
                }
            }
            
            return new DateRangeResult(fromTimestamp, toTimestamp, fromValue, toValue, hasFromValue, hasToValue);
            
        } catch (Exception e) {
            LOGGER.error("[DATE-RANGE-PARSER] Error parsing JSON '{}': {}", jsonValue, e.getMessage(), e);
            return new DateRangeResult(null, null, null, null, false, false);
        }
    }
    
    /**
     * Extracts ZoneId from optionsSettings map.
     * Returns system default if optionsSettings is null or doesn't contain timezone.
     */
    private static ZoneId extractZoneId(Map<String, Object> optionsSettings) {
        if (optionsSettings == null) {
            return DEFAULT_ZONE;
        }
        
        String zone = (String) optionsSettings.get("KristaTimeZone");
        if (zone == null) {
            return DEFAULT_ZONE;
        }
        
        try {
            return ZoneId.of(zone);
        } catch (Exception e) {
            LOGGER.warn("[DATE-RANGE-PARSER] Invalid timezone '{}', using system default", zone);
            return DEFAULT_ZONE;
        }
    }
}

