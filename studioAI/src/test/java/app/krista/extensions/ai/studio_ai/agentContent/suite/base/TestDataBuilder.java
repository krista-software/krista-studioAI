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

package app.krista.extensions.ai.studio_ai.agentContent.suite.base;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Static helpers that build the JSON inputs the {@code generateContentForTopic} catalog request
 * expects. The catalog method takes three String parameters; this class produces the JSON
 * payloads each must contain.
 *
 * <p>All builders are static; this class is not instantiable.</p>
 */
public final class TestDataBuilder {

    private static final Gson GSON = new GsonBuilder().disableHtmlEscaping().create();

    private TestDataBuilder() {
    }

    /**
     * Builds the {@code contentGenerationType} JSON payload — the title/description/icon flags.
     *
     * @param title       whether to generate a title
     * @param description whether to generate a description
     * @param icon        whether to generate an icon
     * @return JSON string suitable for the {@code Content Generation Type} catalog parameter
     */
    public static String contentGenerationType(boolean title, boolean description, boolean icon) {

        Map<String, Object> map = new LinkedHashMap<>();
        map.put("title", title);
        map.put("description", description);
        map.put("icon", icon);
        return GSON.toJson(map);
    }

    /**
     * Builds the {@code conversations} JSON payload — a wrapper containing a list of
     * {@code {conversationName, conversationDescription}} pairs.
     *
     * @param conversations list of name/description pairs
     * @return JSON string suitable for the {@code Conversations} catalog parameter
     */
    public static String conversations(List<Map<String, String>> conversations) {

        Map<String, Object> map = new LinkedHashMap<>();
        List<Map<String, Object>> list = new ArrayList<>();
        for (Map<String, String> c : conversations) {
            list.add(new LinkedHashMap<>(c));
        }
        map.put("conversations", list);
        return GSON.toJson(map);
    }

    /**
     * Convenience for building a single-conversation payload.
     *
     * @param name        the conversation name
     * @param description the conversation description
     * @return JSON string with one conversation entry
     */
    public static String singleConversation(String name, String description) {

        return conversations(List.of(Map.of(
                "conversationName", name,
                "conversationDescription", description)));
    }

    /**
     * Builds the {@code options} JSON payload with topicName + topicDescription.
     *
     * @param topicName        the current agent/topic name
     * @param topicDescription the current agent/topic description
     * @return JSON string suitable for the {@code Options} catalog parameter
     */
    public static String options(String topicName, String topicDescription) {

        Map<String, Object> map = new LinkedHashMap<>();
        map.put("topicName", topicName);
        map.put("topicDescription", topicDescription);
        return GSON.toJson(map);
    }

    /**
     * Builds the {@code options} JSON payload with extra arbitrary keys merged in.
     *
     * @param topicName        the current agent name
     * @param topicDescription the current agent description
     * @param extras           additional key/value entries
     * @return JSON string with extra keys included
     */
    public static String optionsWith(String topicName, String topicDescription, Map<String, Object> extras) {

        Map<String, Object> map = new LinkedHashMap<>();
        map.put("topicName", topicName);
        map.put("topicDescription", topicDescription);
        if (extras != null) {
            map.putAll(extras);
        }
        return GSON.toJson(map);
    }
}
