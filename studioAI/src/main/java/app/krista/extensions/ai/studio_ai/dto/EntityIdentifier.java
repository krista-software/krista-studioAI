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
 * Represents an entity identifier for ENTITY_FULL_DEFINITION requests.
 * Used when LLM identifies specific entities that need full field definitions.
 */
public class EntityIdentifier {

    @SerializedName("entityId")
    private String entityId; // Entity ID for lookup in stored metadata (required for new flow)

    @SerializedName("entityName")
    private String entityName; // Entity name (required)

    @SerializedName("catalogId")
    private String catalogId; // Catalog ID for catalog entities (optional, for backward compatibility)

    @SerializedName("invokerId")
    private String invokerId; // Invoker ID for workspace entities (optional, for backward compatibility)

    @SerializedName("ecosystemName")
    private String ecosystemName; // Ecosystem name (required)

    @SerializedName("domainName")
    private String domainName; // Domain name (required)

    // Constructors
    public EntityIdentifier() {
    }

    public EntityIdentifier(String entityId, String entityName, String catalogId, String invokerId,
                           String ecosystemName, String domainName) {
        this.entityId = entityId;
        this.entityName = entityName;
        this.catalogId = catalogId;
        this.invokerId = invokerId;
        this.ecosystemName = ecosystemName;
        this.domainName = domainName;
    }

    // Getters and Setters
    public String getEntityId() {
        return entityId;
    }

    public void setEntityId(String entityId) {
        this.entityId = entityId;
    }

    public String getEntityName() {
        return entityName;
    }

    public void setEntityName(String entityName) {
        this.entityName = entityName;
    }

    public String getCatalogId() {
        return catalogId;
    }

    public void setCatalogId(String catalogId) {
        this.catalogId = catalogId;
    }

    public String getInvokerId() {
        return invokerId;
    }

    public void setInvokerId(String invokerId) {
        this.invokerId = invokerId;
    }

    public String getEcosystemName() {
        return ecosystemName;
    }

    public void setEcosystemName(String ecosystemName) {
        this.ecosystemName = ecosystemName;
    }

    public String getDomainName() {
        return domainName;
    }

    public void setDomainName(String domainName) {
        this.domainName = domainName;
    }

    @Override
    public String toString() {
        return "EntityIdentifier{" +
                "entityId='" + entityId + '\'' +
                ", entityName='" + entityName + '\'' +
                ", catalogId='" + catalogId + '\'' +
                ", invokerId='" + invokerId + '\'' +
                ", ecosystemName='" + ecosystemName + '\'' +
                ", domainName='" + domainName + '\'' +
                '}';
    }
}

