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

package app.krista.extensions.ai.studio_ai.dto;

import com.google.gson.annotations.SerializedName;

/**
 * Represents a single message in a multi-turn conversation with an LLM.
 * Used for proper conversation history tracking in the native message format
 * that OpenAI and Claude APIs expect.
 * 
 * This is different from ConversationTurn which is used for storing conversation
 * history in the database. ConversationMessage is specifically for LLM API calls.
 */
public class ConversationMessage {
    
    @SerializedName("role")
    private String role; // "system", "user", or "assistant"
    
    @SerializedName("content")
    private String content; // The message content
    
    /**
     * Default constructor for Gson.
     */
    public ConversationMessage() {
    }
    
    /**
     * Constructor with role and content.
     * 
     * @param role The role of the message sender ("system", "user", or "assistant")
     * @param content The message content
     */
    public ConversationMessage(String role, String content) {
        this.role = role;
        this.content = content;
    }
    
    // Getters and Setters
    
    public String getRole() {
        return role;
    }
    
    public void setRole(String role) {
        this.role = role;
    }
    
    public String getContent() {
        return content;
    }
    
    public void setContent(String content) {
        this.content = content;
    }
    
    @Override
    public String toString() {
        return "ConversationMessage{" +
                "role='" + role + '\'' +
                ", content='" + (content != null && content.length() > 100 
                    ? content.substring(0, 100) + "..." 
                    : content) + '\'' +
                '}';
    }
    
    /**
     * Creates a system message.
     */
    public static ConversationMessage system(String content) {
        return new ConversationMessage("system", content);
    }
    
    /**
     * Creates a user message.
     */
    public static ConversationMessage user(String content) {
        return new ConversationMessage("user", content);
    }
    
    /**
     * Creates an assistant message.
     */
    public static ConversationMessage assistant(String content) {
        return new ConversationMessage("assistant", content);
    }
}

