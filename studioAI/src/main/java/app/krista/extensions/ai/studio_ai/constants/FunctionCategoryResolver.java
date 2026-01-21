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

package app.krista.extensions.ai.studio_ai.constants;

import app.krista.extensions.ai.studio_ai.dto.AIContextVariable;
import app.krista.extensions.ai.studio_ai.prompts.*;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

import static app.krista.extensions.ai.studio_ai.constants.FunctionCategoryResolver.FunctionCategory.*;

public class FunctionCategoryResolver {

    public static PromptBuilder get(String functionName, List<AIContextVariable> variables, String query) {
        FunctionCategory functionCategory = get().get(functionName);

        return switch (functionCategory) {
            case DATE -> new PromptBuilderImpl(DateFunctionPrompt.get(variables, query));
            case LIST -> new PromptBuilderImpl(ListFunctionPrompt.get(variables, query));
            case NUMBER -> new PromptBuilderImpl(NumberFunctionPrompt.get(variables, query));
            case STRING -> new PromptBuilderImpl(StringFunctionPrompt.get(variables, query));
            case OPERATOR -> new PromptBuilderImpl(OperatorFunctionPrompt.get(variables, query));
        };
    }

    public static FunctionCategory get(String functionName) {
        return get().get(functionName);
    }

    public enum FunctionCategory {
        STRING,
        DATE,
        LIST,
        OPERATOR,
        NUMBER
    }

    private static Map<String,FunctionCategory> get() {
        Map<String,FunctionCategory> functionMap = new HashMap<>();
        functionMap.put("AddToDate", DATE);
        functionMap.put("SubtractFromDate", DATE);
        functionMap.put("CurrentDate", DATE);
        functionMap.put("StringToDate", DATE);
        functionMap.put("CurrentTime", DATE);
        functionMap.put("DateToString", DATE);
        functionMap.put("DateToMonth", DATE);
        functionMap.put("DateInRange", DATE);
        functionMap.put("DateRangesOverlaps", DATE);
        functionMap.put("DateTimeInRange", DATE);
        functionMap.put("DateTimeRangesOverlaps", DATE);
        functionMap.put("DateToAge", DATE);
        functionMap.put("DaysBetween", DATE);
        functionMap.put("DaysInRange", DATE);
        functionMap.put("FirstDayOfMonth", DATE);
        functionMap.put("FirstDayOfWeek", DATE);
        functionMap.put("Hours", DATE);
        functionMap.put("IsSubDateRange", DATE);
        functionMap.put("IsSubDateTimeRange", DATE);
        functionMap.put("LastDayOfMonth", DATE);
        functionMap.put("LastDayOfWeek", DATE);
        functionMap.put("Minutes", DATE);
        functionMap.put("Seconds", DATE);
        functionMap.put("EqualTo", OPERATOR);
        functionMap.put("NotEqualTo", OPERATOR);
        functionMap.put("GreaterThan", OPERATOR);
        functionMap.put("GreaterThanOrEqualTo", OPERATOR);
        functionMap.put("IsEmpty", OPERATOR);
        functionMap.put("IsNotEmpty", OPERATOR);
        functionMap.put("Length", OPERATOR);
        functionMap.put("LessThan", OPERATOR);
        functionMap.put("LessThanOrEqualTo", OPERATOR);
        functionMap.put("Average", NUMBER);
        functionMap.put("CountEmpty", NUMBER);
        functionMap.put("CountPresent", NUMBER);
        functionMap.put("CountEmptyValuesInListOfMultiField", NUMBER);
        functionMap.put("CountPresentValuesInListOfMultiField", NUMBER);
        functionMap.put("Divide", NUMBER);
        functionMap.put("Maximum", NUMBER);
        functionMap.put("Median", NUMBER);
        functionMap.put("Minimum", NUMBER);
        functionMap.put("Multiply", NUMBER);
        functionMap.put("Round", NUMBER);
        functionMap.put("Subtract", NUMBER);
        functionMap.put("Sum", NUMBER);
        functionMap.put("IsEven", NUMBER);
        functionMap.put("AbsoluteValue", NUMBER);
        functionMap.put("RoundOff", NUMBER);
        functionMap.put("DivideWholeNumber", NUMBER);
        functionMap.put("Remainder", NUMBER);
        functionMap.put("MakeNumber", NUMBER);
        functionMap.put("Contains", STRING);
        functionMap.put("NumberToString", STRING);
        functionMap.put("EndsWith", STRING);
        functionMap.put("FirstIndexOf", STRING);
        functionMap.put("IndexOf", STRING);
        functionMap.put("StringTrim", STRING);
        functionMap.put("StringReplace", STRING);
        functionMap.put("ReplaceFirst", STRING);
        functionMap.put("ReplaceLast", STRING);
        functionMap.put("SubstringBefore", STRING);
        functionMap.put("SubstringAfter", STRING);
        functionMap.put("StringArrayJoin", STRING);
        functionMap.put("RegexMatch", STRING);
        functionMap.put("Split", STRING);
        functionMap.put("StartsWith", STRING);
        functionMap.put("Append", STRING);
        functionMap.put("Capitalize", STRING);
        functionMap.put("HtmlToPlainText", STRING);
        functionMap.put("IsNumber", STRING);
        functionMap.put("ProperNounCase", STRING);
        functionMap.put("Shorten", STRING);
        functionMap.put("ToLowerCase", STRING);
        functionMap.put("ToUpperCase", STRING);
        functionMap.put("Guid", STRING);
        functionMap.put("Lengthen", STRING);
        functionMap.put("SetLength", STRING);
        functionMap.put("ToPrintable", STRING);
        functionMap.put("EqualsIgnoreCase", STRING);
        functionMap.put("SubString", STRING);
        functionMap.put("CompareTextToNumber", STRING);
        functionMap.put("CaseSensitiveSearch", STRING);
        functionMap.put("CaseInSensitiveSearch", STRING);
        functionMap.put("SubStringBetweenStrings", STRING);
        functionMap.put("SubStringListBetweenStrings", STRING);
        functionMap.put("GetStringField", LIST);
        functionMap.put("GetWholeNumberField", LIST);
        functionMap.put("GetDateField", LIST);
        functionMap.put("GetDecimalNumberField", LIST);
        functionMap.put("FirstMatch", LIST);
        functionMap.put("RemoveAll", LIST);
        functionMap.put("ContainsValue", LIST);
        functionMap.put("Remove", LIST);
        functionMap.put("RemoveMatchItem", LIST);
        functionMap.put("AllMatches", LIST);
        functionMap.put("ItemAt", LIST);
        functionMap.put("LeadingItems", LIST);
        functionMap.put("TailingItems", LIST);
        functionMap.put("ReverseList", LIST);
        functionMap.put("DistinctValues", LIST);
        functionMap.put("MakeListFieldNumber", LIST);
        functionMap.put("MultiplyListNumberFields", LIST);
        functionMap.put("AddListNumberFields", LIST);
        functionMap.put("DivideListNumberFields", LIST);
        functionMap.put("SubtractListNumberFields", LIST);
        functionMap.put("GetSize", LIST);
        functionMap.put("IncrementNumber", NUMBER);
        functionMap.put("DecrementNumber", NUMBER);
        functionMap.put("MaxHoursBetweenDates", DATE);
        functionMap.put("MaxMinutesBetweenDates", DATE);
        functionMap.put("QuarterOfYear", DATE);
        functionMap.put("CompareDates", DATE);
        functionMap.put("CountWorkDays", DATE);
        functionMap.put("AddSubtractWorkDays", DATE);
        functionMap.put("DateToEpoch", DATE);
        functionMap.put("EpochToDate", DATE);
        functionMap.put("CreateDate", DATE);
        functionMap.put("TimezoneOffset", DATE);
        functionMap.put("IsFutureDate", DATE);
        functionMap.put("IsPastDate", DATE);
        functionMap.put("IsPrecedingDate", DATE);
        functionMap.put("IsSubsequentDate", DATE);
        functionMap.put("GenerateRandomNumber", NUMBER);
        functionMap.put("GenerateRandomString", STRING);
        return functionMap;
    }
}