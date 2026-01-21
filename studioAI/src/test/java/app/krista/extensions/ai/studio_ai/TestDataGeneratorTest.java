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

import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Disabled;
import org.junit.jupiter.api.Test;

@Disabled
public class TestDataGeneratorTest {

    @Test
    void testPrompt() {
        // given
        int totalCount = 5;
        String fieldType = "Text";
        String fieldName = "Countries";
        String context = "{}";

        Assertions.assertEquals(TestDataGenerator.getPrompt(fieldType, fieldName, context, totalCount), "Generate 5 samples for the field named 'Countries'. Text. Conversation about = World Information Conversation.Topic = World Map.\n" +
                "Answer should be in List JSON format.");
    }

}