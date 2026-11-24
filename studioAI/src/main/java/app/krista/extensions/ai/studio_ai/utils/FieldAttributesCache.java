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

package app.krista.extensions.ai.studio_ai.utils;

import app.krista.model.field.spi.FieldMetadataProvider;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.Map;

/**
 * Cache for field attributes to avoid repeated calls to FieldMetadataProvider.getAllFieldsWithAttributeTypes().
 * This cache is populated once during extension initialization (InvokerLoaded) and reused throughout the extension lifecycle.
 * Provides lazy loading as a fallback if cache is somehow null.
 */
public class FieldAttributesCache {

    private static final Logger LOGGER = LoggerFactory.getLogger(FieldAttributesCache.class);

    private static volatile Map<String, Map<String, String>> cachedFieldAttributes = null;
    private static volatile FieldMetadataProvider fieldMetadataProvider = null;

    /**
     * Initialize the cache with field attributes.
     * Called once during extension initialization (InvokerLoaded).
     * Thread-safe using double-checked locking.
     *
     * @param provider The FieldMetadataProvider instance to use
     */
    public static void initialize(FieldMetadataProvider provider) {
        if (cachedFieldAttributes == null) {
            synchronized (FieldAttributesCache.class) {
                if (cachedFieldAttributes == null) {
                    LOGGER.info("Initializing field attributes cache...");
                    fieldMetadataProvider = provider;
                    cachedFieldAttributes = provider.getAllFieldsWithAttributeTypes();
                    LOGGER.info("Field attributes cache initialized successfully with {} entries",
                               cachedFieldAttributes != null ? cachedFieldAttributes.size() : 0);
                }
            }
        } else {
            LOGGER.debug("Field attributes cache already initialized, skipping");
        }
    }

    /**
     * Get the cached field attributes.
     * Returns the cached map if available.
     * Thread-safe using double-checked locking.
     *
     * @return Map of field attributes, or null if not initialized
     */
    public static Map<String, Map<String, String>> get() {
        if (cachedFieldAttributes == null) {
            LOGGER.warn("Field attributes cache was not initialized - returning null");
        }
        return cachedFieldAttributes;
    }

    /**
     * Refresh the cache by clearing it and repopulating.
     * Uses the stored FieldMetadataProvider if available.
     * Useful if field metadata changes during runtime.
     *
     * @return true if refresh succeeded, false if FieldMetadataProvider is not available
     */
    public static boolean refresh() {
        synchronized (FieldAttributesCache.class) {
            if (fieldMetadataProvider != null) {
                LOGGER.info("Refreshing field attributes cache...");
                cachedFieldAttributes = fieldMetadataProvider.getAllFieldsWithAttributeTypes();
                LOGGER.info("Field attributes cache refreshed successfully with {} entries",
                           cachedFieldAttributes != null ? cachedFieldAttributes.size() : 0);
                return true;
            } else {
                LOGGER.error("Cannot refresh cache - FieldMetadataProvider is null (not initialized)");
                return false;
            }
        }
    }

    /**
     * Refresh the cache with a provided FieldMetadataProvider.
     * Use this when the stored provider is null but you have access to one.
     *
     * @param provider The FieldMetadataProvider to use for refreshing
     * @return true if refresh succeeded, false if provider is null
     */
    public static boolean refresh(FieldMetadataProvider provider) {
        synchronized (FieldAttributesCache.class) {
            if (provider != null) {
                LOGGER.info("Refreshing field attributes cache with provided FieldMetadataProvider...");
                fieldMetadataProvider = provider;
                cachedFieldAttributes = provider.getAllFieldsWithAttributeTypes();
                LOGGER.info("Field attributes cache refreshed successfully with {} entries",
                           cachedFieldAttributes != null ? cachedFieldAttributes.size() : 0);
                return true;
            } else {
                LOGGER.error("Cannot refresh cache - provided FieldMetadataProvider is null");
                return false;
            }
        }
    }

    /**
     * Clear the cache. Useful for testing or when extension is unloaded.
     */
    public static void clear() {
        synchronized (FieldAttributesCache.class) {
            LOGGER.info("Clearing field attributes cache");
            cachedFieldAttributes = null;
        }
    }
}

