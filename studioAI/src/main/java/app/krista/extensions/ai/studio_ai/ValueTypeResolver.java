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

package app.krista.extensions.ai.studio_ai;

import org.apache.commons.lang3.math.NumberUtils;

import java.util.HashMap;
import java.util.Map;

public class ValueTypeResolver {

    public static String get(String type, String value) {
        if (type == null) {
            return "Text";
        }
        switch (type) {
            case "Function":
                String valueType = getFunctionMap().get(value);
                return valueType == null ? "Text" : valueType;
            case "Variable":
                // TODO
                return "Text";
            case "Constant":
                if (NumberUtils.isCreatable(value)) {
                    return "Number";
                }
                break;
        }
        return "Text";
    }


    private static Map<String,String> getFunctionMap() {
        Map<String,String> functionMap = new HashMap<>();
        functionMap.put("AddToDate", "Long");
        functionMap.put("SubtractFromDate", "Long");
        functionMap.put("CurrentDate", "Long");
        functionMap.put("StringToDate", "Long");
        functionMap.put("CurrentTime", "Long");
        functionMap.put("DateToString", "Text");
        functionMap.put("DateToMonth", "Text");
        functionMap.put("DateInRange", "Boolean");
        functionMap.put("DateRangesOverlaps", "Boolean");
        functionMap.put("DateTimeInRange", "Boolean");
        functionMap.put("DateTimeRangesOverlaps", "Boolean");
        functionMap.put("DateToAge", "Double");
        functionMap.put("DaysBetween", "Double");
        functionMap.put("DaysInRange", "Double");
        functionMap.put("FirstDayOfMonth", "Long");
        functionMap.put("FirstDayOfWeek", "Long");
        functionMap.put("Hours", "Double");
        functionMap.put("IsSubDateRange", "Boolean");
        functionMap.put("IsSubDateTimeRange", "Boolean");
        functionMap.put("LastDayOfMonth", "Long");
        functionMap.put("LastDayOfWeek", "Long");
        functionMap.put("Minutes", "Double");
        functionMap.put("Seconds", "Double");
        functionMap.put("EqualTo", "Boolean");
        functionMap.put("NotEqualTo", "Boolean");
        functionMap.put("GreaterThan", "Boolean");
        functionMap.put("GreaterThanOrEqualTo", "Boolean");
        functionMap.put("IsEmpty", "Boolean");
        functionMap.put("IsNotEmpty", "Boolean");
        functionMap.put("Length", "Double");
        functionMap.put("LessThan", "Boolean");
        functionMap.put("LessThanOrEqualTo", "Boolean");
        functionMap.put("Average", "Double");
        functionMap.put("CountEmpty", "Double");
        functionMap.put("CountPresent", "Double");
        functionMap.put("CountEmptyValuesInListOfMultiField", "Double");
        functionMap.put("CountPresentValuesInListOfMultiField", "Double");
        functionMap.put("Divide", "Double");
        functionMap.put("Maximum", "Double");
        functionMap.put("Median", "Double");
        functionMap.put("Minimum", "Double");
        functionMap.put("Multiply", "Double");
        functionMap.put("Round", "Double");
        functionMap.put("Subtract", "Double");
        functionMap.put("Sum", "Double");
        functionMap.put("IsEven", "Boolean");
        functionMap.put("AbsoluteValue", "Double");
        functionMap.put("RoundOff", "Double");
        functionMap.put("DivideWholeNumber", "Double");
        functionMap.put("Remainder", "Double");
        functionMap.put("MakeNumber", "Double");
        functionMap.put("Contains", "Boolean");
        functionMap.put("NumberToString", "Text");
        functionMap.put("EndsWith", "Boolean");
        functionMap.put("FirstIndexOf", "Double");
        functionMap.put("IndexOf", "Double");
        functionMap.put("StringTrim", "Text");
        functionMap.put("StringReplace", "Text");
        functionMap.put("ReplaceFirst", "Text");
        functionMap.put("ReplaceLast", "Text");
        functionMap.put("SubstringBefore", "Text");
        functionMap.put("SubstringAfter", "Text");
        functionMap.put("StringArrayJoin", "Text");
        functionMap.put("RegexMatch", "Boolean");
        functionMap.put("Split", "Text");
        functionMap.put("StartsWith", "Boolean");
        functionMap.put("Append", "Text");
        functionMap.put("Capitalize", "Text");
        functionMap.put("HtmlToPlainText", "Text");
        functionMap.put("IsNumber", "Boolean");
        functionMap.put("ProperNounCase", "Text");
        functionMap.put("Shorten", "Text");
        functionMap.put("ToLowerCase", "Text");
        functionMap.put("ToUpperCase", "Text");
        functionMap.put("Guid", "Text");
        functionMap.put("Lengthen", "Text");
        functionMap.put("SetLength", "Text");
        functionMap.put("ToPrintable", "Text");
        functionMap.put("EqualsIgnoreCase", "Boolean");
        functionMap.put("SubString", "Text");
        functionMap.put("CompareTextToNumber", "Boolean");
        functionMap.put("CaseSensitiveSearch", "Boolean");
        functionMap.put("CaseInSensitiveSearch", "Boolean");
        functionMap.put("SubStringBetweenStrings", "Text");
        functionMap.put("SubStringListBetweenStrings", "[]");
        functionMap.put("GetStringField", "Text");
        functionMap.put("GetWholeNumberField", "Double");
        functionMap.put("GetDateField", "Long");
        functionMap.put("GetDecimalNumberField", "Long");
        functionMap.put("FirstMatch", "Text");
        functionMap.put("RemoveAll", "[]");
        functionMap.put("ContainsValue", "Boolean");
        functionMap.put("Remove", "[]");
        functionMap.put("RemoveMatchItem", "[]");
        functionMap.put("AllMatches", "[]");
        functionMap.put("ItemAt", "Text");
        functionMap.put("LeadingItems", "[]");
        functionMap.put("TailingItems", "[]");
        functionMap.put("ReverseList", "[]");
        functionMap.put("DistinctValues", "[]");
        functionMap.put("MakeListFieldNumber", "[]");
        functionMap.put("MultiplyListNumberFields", "[]");
        functionMap.put("AddListNumberFields", "[]");
        functionMap.put("DivideListNumberFields", "[]");
        functionMap.put("SubtractListNumberFields", "[]");
        functionMap.put("GetSize", "Double");
        functionMap.put("IncrementNumber", "Double");
        functionMap.put("DecrementNumber", "Double");
        functionMap.put("MaxHoursBetweenDates", "Double");
        functionMap.put("MaxMinutesBetweenDates", "Double");
        functionMap.put("QuarterOfYear", "Double");
        functionMap.put("CompareDates", "Boolean");
        functionMap.put("CountWorkDays", "Double");
        functionMap.put("AddSubtractWorkDays", "Long");
        functionMap.put("DateToEpoch", "Double");
        functionMap.put("EpochToDate", "Long");
        functionMap.put("CreateDate", "Long");
        functionMap.put("TimezoneOffset", "Double");
        functionMap.put("IsFutureDate", "Boolean");
        functionMap.put("IsPastDate", "Boolean");
        functionMap.put("IsPrecedingDate", "Boolean");
        functionMap.put("IsSubsequentDate", "Boolean");
        functionMap.put("GenerateRandomNumber", "Double");
        functionMap.put("GenerateRandomString", "Text");
        return functionMap;
    }
}