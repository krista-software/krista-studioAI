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

package app.krista.extensions.ai.studio_ai.step_json_builder;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.text.ParseException;
import java.text.SimpleDateFormat;
import java.util.Calendar;
import java.util.Date;
import java.util.List;
import java.util.Map;

/**
 * Type-specific formatting of raw values into Krista expression strings.
 *
 * <p>This is a package-private utility class used exclusively by {@link DefaultValueBuilder}.
 * All methods are package-private and static. No external callers should reference this class
 * directly — all public API surface lives on {@link DefaultValueBuilder}.</p>
 *
 * <p>Each {@code format*} method accepts a raw value (as produced by Gson deserialization) and
 * returns the Krista expression string for the corresponding field type.</p>
 */
final class DefaultValueFormatter {

    private static final Logger LOGGER = LoggerFactory.getLogger(DefaultValueFormatter.class);

    private static final String[] TIME_FORMATS = {
        "HH:mm",
        "HH:mm:ss",
        "hh:mm a",
        "hh:mm:ss a"
    };

    private static final String[] DATE_FORMATS = {
        "dd-MM-yyyy",
        "dd/MM/yyyy",
        "MM-dd-yyyy",
        "MM/dd/yyyy",
        "yyyy-MM-dd",
        "yyyy/MM/dd",
        "dd-MM-yyyy HH:mm:ss",
        "dd/MM/yyyy HH:mm:ss",
        "yyyy-MM-dd HH:mm:ss",
        "yyyy-MM-dd'T'HH:mm:ss",
        "yyyy-MM-dd'T'HH:mm:ss.SSS'Z'"
    };

    private DefaultValueFormatter() {
        // Utility class — prevent instantiation
    }

    /**
     * Formats the raw value into the expression string format based on field type.
     *
     * @param rawValue     The raw default value
     * @param variableType The field type
     * @return Formatted expression string
     */
    static String formatExpression(Object rawValue, String variableType) {
        if (rawValue == null) {
            return "";
        }

        return switch (variableType) {
            case "Number", "Currency", "Percentage", "Unit", "Rating" ->
                    formatNumericExpression(rawValue, variableType);
            case "Switch" -> formatBooleanExpression(rawValue);
            case "PickList", "Checkboxes" -> formatArrayExpression(rawValue);
            case "List" -> formatListExpression(rawValue);
            case "MultiField" -> formatMultiFieldExpression(rawValue);
            case "Address", "Location" -> formatCompositeObjectExpression(rawValue);
            case "Phone" -> formatPhoneExpression(rawValue);
            case "Text", "Email", "Paragraph", "ProperNoun", "Person", "Identifier",
                 "Label", "Street", "Street2", "City", "State", "PostalCode", "Country",
                 "PickOne", "RichText" -> formatTextExpression(rawValue);
            case "Date", "Time", "DateTime" -> formatTimestampExpression(rawValue);
            case "DateRange", "DateTimeRange" -> formatDateRangeExpression(rawValue);
            default -> formatTextExpression(rawValue);
        };
    }

    static String formatNumericExpression(Object rawValue) {
        return formatNumericExpression(rawValue, null);
    }

    /**
     * Formats numeric expression.
     *
     * @param rawValue     The raw numeric value
     * @param variableType The field type (e.g., "Number", "Percentage", "Currency")
     * @return Formatted numeric expression string
     */
    static String formatNumericExpression(Object rawValue, String variableType) {
        if (rawValue == null) {
            return "0";
        }
        return String.valueOf(rawValue);
    }

    /**
     * Parses an object to Double.
     *
     * @param value The value to parse
     * @return Double value or null if parsing fails
     */
    static Double parseDouble(Object value) {
        if (value == null) {
            return null;
        }
        if (value instanceof Number) {
            return ((Number) value).doubleValue();
        }
        try {
            return Double.parseDouble(value.toString());
        } catch (NumberFormatException e) {
            return null;
        }
    }

    static String formatBooleanExpression(Object rawValue) {
        if (rawValue instanceof Boolean) {
            return rawValue.toString();
        }
        return String.valueOf(rawValue).toLowerCase();
    }

    static String formatArrayExpression(Object rawValue) {
        if (rawValue instanceof List<?> list) {
            StringBuilder sb = new StringBuilder("[");
            for (int i = 0; i < list.size(); i++) {
                if (i > 0) sb.append(",");
                sb.append("\"").append(list.get(i)).append("\"");
            }
            sb.append("]");
            return sb.toString();
        }
        return formatTextExpression(rawValue);
    }

    static String formatListExpression(Object rawValue) {
        if (rawValue instanceof List<?> list) {
            return toJsonExpression(list);
        }
        return formatTextExpression(rawValue);
    }

    /**
     * Formats a List expression with inner item type awareness.
     * Each item is converted using the inner type's formatExpression (e.g., DateRange items
     * get their from/to date strings converted to timestamps).
     */
    static String formatListExpression(Object rawValue, String innerItemType) {
        if (!(rawValue instanceof List<?> list)) {
            return formatTextExpression(rawValue);
        }
        if (innerItemType == null || innerItemType.isEmpty()) {
            return toJsonExpression(list);
        }
        StringBuilder sb = new StringBuilder("[");
        for (int i = 0; i < list.size(); i++) {
            if (i > 0) sb.append(",");
            sb.append(formatExpression(list.get(i), innerItemType));
        }
        sb.append("]");
        LOGGER.debug("formatListExpression: converted {} items with innerType '{}'", list.size(), innerItemType);
        return sb.toString();
    }

    /**
     * Schema-aware List formatting for when inner type is MultiField/Entity.
     * Each item is converted using the subfield schema for type-aware date conversion.
     */
    static String formatListExpression(Object rawValue, String innerItemType, Map<String, Object> innerSchema) {
        if (!(rawValue instanceof List<?> list)) {
            return formatTextExpression(rawValue);
        }
        if (innerItemType == null || innerItemType.isEmpty()) {
            return toJsonExpression(list);
        }
        StringBuilder sb = new StringBuilder("[");
        for (int i = 0; i < list.size(); i++) {
            if (i > 0) sb.append(",");
            if (isMultiFieldLikeType(innerItemType) && innerSchema != null) {
                sb.append(formatMultiFieldExpression(list.get(i), innerSchema));
            } else {
                sb.append(formatExpression(list.get(i), innerItemType));
            }
        }
        sb.append("]");
        LOGGER.debug("formatListExpression: converted {} items with innerType '{}' and schema", list.size(), innerItemType);
        return sb.toString();
    }

    static String formatMultiFieldExpression(Object rawValue) {
        if (rawValue instanceof Map<?, ?>) {
            return "(" + toJsonExpression(rawValue) + ")";
        }
        return formatTextExpression(rawValue);
    }

    /**
     * Type-aware MultiField expression formatting. Uses the subfieldSchema to apply
     * type-specific conversion (e.g., Date → epoch milliseconds) for each subfield value.
     *
     * <p>Schema format: Map where keys are subfield names and values are either:</p>
     * <ul>
     *   <li>a String: simple type name (e.g., "Date", "Text")</li>
     *   <li>a Map with "type", and optionally "fields" (for nested MultiField) or "innerType"/"innerFields" (for List)</li>
     * </ul>
     */
    @SuppressWarnings("unchecked")
    static String formatMultiFieldExpression(Object rawValue, Map<String, Object> subfieldSchema) {
        if (!(rawValue instanceof Map<?, ?> map)) {
            return formatTextExpression(rawValue);
        }
        if (subfieldSchema == null || subfieldSchema.isEmpty()) {
            return "(" + toJsonExpression(rawValue) + ")";
        }
        StringBuilder sb = new StringBuilder("({");
        boolean first = true;
        for (Map.Entry<?, ?> entry : map.entrySet()) {
            if (!first) sb.append(",");
            first = false;
            appendMultiFieldEntry(sb, entry, subfieldSchema);
        }
        sb.append("})");
        LOGGER.debug("formatMultiFieldExpression: type-aware conversion with schema for {} fields", map.size());
        return sb.toString();
    }

    @SuppressWarnings("unchecked")
    private static void appendMultiFieldEntry(StringBuilder sb, Map.Entry<?, ?> entry, Map<String, Object> subfieldSchema) {
        String key = entry.getKey().toString();
        Object value = entry.getValue();
        sb.append("\"").append(key).append("\":");

        Object schemaEntry = subfieldSchema.get(key);
        if (schemaEntry instanceof String sfType) {
            sb.append(formatExpression(value, sfType));
        } else if (schemaEntry instanceof Map<?, ?> sfDescriptor) {
            appendSchemaDescriptorValue(sb, value, (Map<String, Object>) sfDescriptor);
        } else {
            sb.append(toJsonExpression(value));
        }
    }

    @SuppressWarnings("unchecked")
    private static void appendSchemaDescriptorValue(StringBuilder sb, Object value, Map<String, Object> sfDescriptor) {
        String sfType = (String) sfDescriptor.get("type");
        if (isMultiFieldLikeType(sfType)) {
            Map<String, Object> nestedSchema = (Map<String, Object>) sfDescriptor.get("fields");
            sb.append(formatMultiFieldExpression(value, nestedSchema));
        } else if ("List".equals(sfType)) {
            appendListDescriptorValue(sb, value, sfDescriptor);
        } else {
            sb.append(formatExpression(value, sfType != null ? sfType : "Text"));
        }
    }

    @SuppressWarnings("unchecked")
    private static void appendListDescriptorValue(StringBuilder sb, Object value, Map<String, Object> sfDescriptor) {
        String innerType = (String) sfDescriptor.get("innerType");
        Map<String, Object> innerFields = (Map<String, Object>) sfDescriptor.get("innerFields");
        if (innerType != null && innerFields != null && isMultiFieldLikeType(innerType)) {
            sb.append(formatListExpression(value, innerType, innerFields));
        } else if (innerType != null) {
            sb.append(formatListExpression(value, innerType));
        } else {
            sb.append(toJsonExpression(value));
        }
    }

    /**
     * Formats composite object types (Address, Location) as JSON wrapped in parentheses.
     * Converts Map to proper JSON format: ({"street":"123 Main St","city":"Springfield",...})
     */
    static String formatCompositeObjectExpression(Object rawValue) {
        if (rawValue instanceof Map<?, ?>) {
            return "(" + toJsonExpression(rawValue) + ")";
        }
        return formatTextExpression(rawValue);
    }

    static String formatPhoneExpression(Object rawValue) {
        if (rawValue instanceof Map<?, ?> map) {
            Object countryCode = map.get("countryCode");
            Object nationalNumber = map.get("nationalNumber");
            return String.format("({countryCode:%s,nationalNumber:%s})",
                    countryCode != null ? countryCode : 1,
                    nationalNumber != null ? nationalNumber : 0);
        }
        return "({countryCode:1,nationalNumber:0})";
    }

    static String formatTextExpression(Object rawValue) {
        return "\"" + rawValue.toString() + "\"";
    }

    /**
     * Formats a DateRange/DateTimeRange defaultValue expression.
     *
     * <p>Accepts a Map with "from" and "to" keys containing date strings in
     * "dd-MM-yyyy HH:mm:ss" format (or any format supported by
     * {@link #formatTimestampExpression}), and returns the Krista date-range
     * expression format: {@code ({from:epoch-ms,to:epoch-ms})}.</p>
     *
     * @param rawValue The raw value — expected to be a Map with "from" and "to"
     * @return Formatted expression string, e.g. "({from:1746057600000,to:1751241600000})"
     */
    static String formatDateRangeExpression(Object rawValue) {
        if (rawValue instanceof Map<?, ?> map) {
            Object fromRaw = map.get("from");
            Object toRaw = map.get("to");
            if (fromRaw != null && toRaw != null) {
                String fromEpoch = formatTimestampExpression(fromRaw);
                String toEpoch = formatTimestampExpression(toRaw);
                return "({from:" + fromEpoch + ",to:" + toEpoch + "})";
            }
        }
        LOGGER.warn("DateRange defaultValue has unexpected format (expected Map with 'from'/'to'): {}", rawValue);
        return formatTextExpression(rawValue);
    }

    /**
     * Formats timestamp expression for Date/DateTime/Time fields.
     *
     * <p>For Time fields: Converts time strings to milliseconds since midnight (0-86399999)</p>
     * <p>For Date/DateTime fields: Converts date strings to milliseconds since epoch</p>
     *
     * @param rawValue The raw date/time value (can be timestamp or date/time string)
     * @return Timestamp in milliseconds as string
     */
    static String formatTimestampExpression(Object rawValue) {
        if (rawValue == null) {
            return "0";
        }
        if (rawValue instanceof Number) {
            return String.valueOf(((Number) rawValue).longValue());
        }

        String dateTimeStr = rawValue.toString().trim();

        String asNumeric = tryParseNumericString(dateTimeStr);
        if (asNumeric != null) {
            return asNumeric;
        }

        String asTime = tryParseTimeString(dateTimeStr);
        if (asTime != null) {
            return asTime;
        }

        String asDate = tryParseDateString(dateTimeStr);
        if (asDate != null) {
            return asDate;
        }

        LOGGER.warn("Failed to parse date/time string '{}' - using current time as fallback", dateTimeStr);
        return String.valueOf(System.currentTimeMillis());
    }

    private static String tryParseNumericString(String dateTimeStr) {
        try {
            long timestamp = Long.parseLong(dateTimeStr);
            return String.valueOf(timestamp);
        } catch (NumberFormatException e) {
            return null;
        }
    }

    private static String tryParseTimeString(String dateTimeStr) {
        for (String format : TIME_FORMATS) {
            String result = tryParseWithFormat(dateTimeStr, format, true);
            if (result != null) {
                return result;
            }
        }
        return null;
    }

    private static String tryParseDateString(String dateTimeStr) {
        for (String format : DATE_FORMATS) {
            String result = tryParseWithFormat(dateTimeStr, format, false);
            if (result != null) {
                return result;
            }
        }
        return null;
    }

    private static String tryParseWithFormat(String dateTimeStr, String format, boolean isTimeOnly) {
        try {
            SimpleDateFormat sdf = new SimpleDateFormat(format);
            sdf.setLenient(false);
            Date parsed = sdf.parse(dateTimeStr);
            if (isTimeOnly) {
                long timestamp = buildTimestampFromTimeComponents(parsed, dateTimeStr, format);
                return String.valueOf(timestamp);
            }
            long timestamp = parsed.getTime();
            LOGGER.debug("Parsed date '{}' using format '{}' to timestamp: {}", dateTimeStr, format, timestamp);
            return String.valueOf(timestamp);
        } catch (ParseException e) {
            return null;
        }
    }

    private static long buildTimestampFromTimeComponents(Date parsedTime, String dateTimeStr, String format) {
        Calendar parsedCal = Calendar.getInstance();
        parsedCal.setTime(parsedTime);

        int hour = parsedCal.get(Calendar.HOUR_OF_DAY);
        int minute = parsedCal.get(Calendar.MINUTE);
        int second = parsedCal.get(Calendar.SECOND);
        int millisecond = parsedCal.get(Calendar.MILLISECOND);

        Calendar todayCal = Calendar.getInstance();
        todayCal.set(Calendar.HOUR_OF_DAY, hour);
        todayCal.set(Calendar.MINUTE, minute);
        todayCal.set(Calendar.SECOND, second);
        todayCal.set(Calendar.MILLISECOND, millisecond);

        long timestamp = todayCal.getTimeInMillis();
        LOGGER.debug("Parsed time '{}' using format '{}' to timestamp (today at {}:{}): {}",
                dateTimeStr, format, hour, minute, timestamp);
        return timestamp;
    }

    /**
     * Recursively serialises a Gson-parsed value into a valid JSON expression string.
     * Handles Gson's Double→integer conversion (e.g., 1.0 → 1, 5.551234567E9 → 5551234567).
     *
     * @param value The value to serialise (may be null, Number, Boolean, String, List, or Map)
     * @return JSON expression string
     */
    static String toJsonExpression(Object value) {
        if (value == null) return "null";
        if (value instanceof Number num) {
            return formatJsonNumber(num);
        }
        if (value instanceof Boolean) return value.toString();
        if (value instanceof String) return "\"" + value + "\"";
        if (value instanceof List<?> list) {
            return formatJsonList(list);
        }
        if (value instanceof Map<?, ?> map) {
            return formatJsonMap(map);
        }
        return "\"" + value + "\"";
    }

    private static String formatJsonNumber(Number num) {
        if (num instanceof Double && num.doubleValue() == Math.floor(num.doubleValue())
                && !Double.isInfinite(num.doubleValue())) {
            return String.valueOf(num.longValue());
        }
        return num.toString();
    }

    private static String formatJsonList(List<?> list) {
        StringBuilder sb = new StringBuilder("[");
        for (int i = 0; i < list.size(); i++) {
            if (i > 0) sb.append(",");
            sb.append(toJsonExpression(list.get(i)));
        }
        return sb.append("]").toString();
    }

    private static String formatJsonMap(Map<?, ?> map) {
        StringBuilder sb = new StringBuilder("{");
        boolean first = true;
        for (Map.Entry<?, ?> entry : map.entrySet()) {
            if (!first) sb.append(",");
            first = false;
            sb.append("\"").append(entry.getKey()).append("\":").append(toJsonExpression(entry.getValue()));
        }
        return sb.append("}").toString();
    }

    static boolean isMultiFieldLikeType(String type) {
        return "MultiField".equals(type) || "Entity".equals(type) || "EntityReference".equals(type);
    }
}
