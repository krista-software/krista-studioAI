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
 * Represents a single turn in a multi-round conversation during the analysis phase.
 * Used to track conversation history between user and assistant.
 */
public class ConversationTurn {
    
    @SerializedName("role")
    private String role; // "user" or "assistant"
    
    @SerializedName("message")
    private String message; // The message content
    
    @SerializedName("timestamp")
    private long timestamp; // Unix timestamp in milliseconds
    
    public ConversationTurn() {
        // Default constructor for Gson
    }
    
    public ConversationTurn(String role, String message) {
        this.role = role;
        this.message = message;
        this.timestamp = System.currentTimeMillis();
    }
    
    public ConversationTurn(String role, String message, long timestamp) {
        this.role = role;
        this.message = message;
        this.timestamp = timestamp;
    }

    // Getters and Setters
    public String getRole() {
        return role;
    }

    public void setRole(String role) {
        this.role = role;
    }

    public String getMessage() {
        return message;
    }

    public void setMessage(String message) {
        this.message = message;
    }

    public long getTimestamp() {
        return timestamp;
    }

    public void setTimestamp(long timestamp) {
        this.timestamp = timestamp;
    }

    @Override
    public String toString() {
        return "ConversationTurn{" +
                "role='" + role + '\'' +
                ", message='" + message + '\'' +
                ", timestamp=" + timestamp +
                '}';
    }
}

