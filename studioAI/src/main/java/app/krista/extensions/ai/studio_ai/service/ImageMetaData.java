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

import com.google.gson.annotations.SerializedName;

/**
 * DTO for OpenAI Image Generation API response metadata.
 * Contains information about a single generated image.
 *
 * <p>The OpenAI image-generation API returns one of two payload shapes per item depending on
 * the model and {@code response_format}:</p>
 * <ul>
 *   <li>{@code "url": "https://..."} — DALL-E models and gpt-image-* when {@code response_format=url}</li>
 *   <li>{@code "b64_json": "<base64>"} — gpt-image-* family (always for the GPT image models,
 *       which do not support {@code response_format=url} despite what some docs suggest)</li>
 * </ul>
 *
 * <p>Both fields are deserialised so callers can handle whichever shape the active model
 * actually emits.</p>
 */
public class ImageMetaData {

    private String url;

    @SerializedName("b64_json")
    private String b64Json;

    public String getUrl() {

        return url;
    }

    public void setUrl(String url) {

        this.url = url;
    }

    public String getB64Json() {

        return b64Json;
    }

    public void setB64Json(String b64Json) {

        this.b64Json = b64Json;
    }
}

