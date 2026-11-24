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

package app.krista.extensions.ai.studio_ai.stepGeneration.suite.fixtures;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Pre-built workspace entity descriptors that match the shape captured from real workspaces and
 * documented in {@code STEPS_REFERENCE.md §5}.
 *
 * <p>Two flavours:</p>
 * <ul>
 *   <li><b>Pre-built constants</b> — {@link #mailDetails()}, {@link #order()}: representative
 *       shapes that cover both workspace entities (with invokers) and catalog entities.</li>
 *   <li><b>Programmatic builder</b> — {@link #builder(String)}: assemble synthesised entities for
 *       tests that need shapes the captured fixtures don't provide.</li>
 * </ul>
 *
 * <p>Each fixture is a {@code Map<String, Object>} ready to drop into the {@code workspaceEntitiesMetaData}
 * list of the options JSON. UUID-shaped identifiers are deterministic placeholders.</p>
 */
public final class EntityFixtures {

    private EntityFixtures() {

    }

    /**
     * Returns a Mail Details entity (workspace entity from the Gmail extension). Carries one
     * invoker, fourteen fields including a searchable Subject (Text), a List of Label, RichText,
     * Switch, Date, and File types.
     *
     * @return a freshly built entity descriptor
     */
    public static Map<String, Object> mailDetails() {

        Map<String, Object> entity = baseEntity(
                "Mail Details",
                "localDomainEntity_test_mail_details_0001",
                "Essentials",
                "catEntryEcosystem_test_essentials_0001",
                "Collaboration",
                "catEntryDomain_test_collaboration_0001",
                "cat_test_global_0001",
                "Krista Global Catalog",
                "APPLIANCE");
        Map<String, Object> invoker = new LinkedHashMap<>();
        invoker.put("extensionName", "Gmail Extension");
        invoker.put("invokerId", "INV_test_gmail_0001");
        invoker.put("invokerName", "Gmail Extension");
        entity.put("invokers", List.of(invoker));
        entity.put("fieldsProperties", List.of(
                fieldProperty("From", "com.krista.fields.Text"),
                fieldProperty("To", "com.krista.fields.Text"),
                fieldProperty("Message", "com.krista.fields.RichText"),
                fieldProperty("Subject", "com.krista.fields.Text"),
                fieldProperty("File Attachment", "com.krista.fields.File"),
                fieldProperty("Item attachment", "com.krista.fields.List"),
                fieldProperty("Reference attachment", "com.krista.fields.File"),
                fieldProperty("Message ID", "com.krista.fields.Text"),
                fieldProperty("Cc", "com.krista.fields.Text"),
                fieldProperty("Bcc", "com.krista.fields.Text"),
                fieldProperty("Is Read", "com.krista.fields.Switch"),
                fieldProperty("ReplyTo", "com.krista.fields.Text"),
                fieldProperty("Send Date and Time", "com.krista.fields.Date"),
                fieldProperty("Received Date and Time", "com.krista.fields.Date")));
        return entity;
    }

    /**
     * Returns an Order entity (catalog entity, no invokers). Two simple Text fields.
     *
     * @return a freshly built entity descriptor
     */
    public static Map<String, Object> order() {

        Map<String, Object> entity = baseEntity(
                "Order",
                "localDomainEntity_test_order_0001",
                "Krista",
                "catEntryEcosystem_test_krista_0001",
                "Entity Storage",
                "catEntryDomain_test_storage_0001",
                "cat_test_global_0001",
                "Krista Global Catalog",
                "APPLIANCE");
        entity.put("invokers", new ArrayList<>());
        entity.put("isCatalogEntity", true);
        entity.put("fieldsProperties", List.of(
                fieldProperty("Order Id", "com.krista.fields.Text"),
                fieldProperty("Name", "com.krista.fields.Text")));
        return entity;
    }

    /**
     * Returns a programmatic entity builder for tests that need a shape not provided by the
     * pre-built fixtures.
     *
     * @param entityName the entity's user-visible name
     * @return a new entity builder
     */
    public static EntityBuilder builder(String entityName) {

        return new EntityBuilder(entityName);
    }

    private static Map<String, Object> baseEntity(String name, String entityId,
                                                   String ecosystemName, String ecosystemId,
                                                   String domainName, String domainId,
                                                   String catalogId, String catalogName,
                                                   String catalogType) {

        Map<String, Object> entity = new LinkedHashMap<>();
        entity.put("entityName", name);
        entity.put("entityId", entityId);
        entity.put("ecosystemName", ecosystemName);
        entity.put("ecosystemId", ecosystemId);
        entity.put("domainName", domainName);
        entity.put("domainId", domainId);
        entity.put("catalogId", catalogId);
        entity.put("catalogName", catalogName);
        entity.put("catalogType", catalogType);
        return entity;
    }

    private static Map<String, Object> fieldProperty(String fieldName, String fieldType) {

        Map<String, Object> field = new LinkedHashMap<>();
        Map<String, Object> fieldDef = new LinkedHashMap<>();
        fieldDef.put("fieldType", fieldType);
        field.put("fieldName", fieldName);
        field.put("field", fieldDef);
        return field;
    }

    /** Programmatic builder for synthesised entities. */
    public static final class EntityBuilder {

        private final Map<String, Object> entity;
        private final List<Map<String, Object>> fields = new ArrayList<>();
        private final List<Map<String, Object>> invokers = new ArrayList<>();
        private boolean catalogEntity;

        private EntityBuilder(String name) {

            String slug = name.replaceAll("[^A-Za-z0-9]", "_").toLowerCase();
            entity = baseEntity(name,
                    "localDomainEntity_test_" + slug + "_0001",
                    "TestEcosystem", "catEntryEcosystem_test_synth_0001",
                    "TestDomain", "catEntryDomain_test_synth_0001",
                    "cat_test_global_0001", "Krista Global Catalog", "APPLIANCE");
        }

        /**
         * Adds a field with a simple type.
         *
         * @param fieldName field name
         * @param fieldType fully qualified field type (e.g. {@code com.krista.fields.Text})
         * @return this builder
         */
        public EntityBuilder withField(String fieldName, String fieldType) {

            fields.add(fieldProperty(fieldName, fieldType));
            return this;
        }

        /**
         * Marks the entity as a catalog entity (no invokers, isCatalogEntity true).
         *
         * @return this builder
         */
        public EntityBuilder asCatalogEntity() {

            catalogEntity = true;
            return this;
        }

        /**
         * Adds an invoker (extension binding) to this entity.
         *
         * @param extensionName extension display name
         * @param invokerId     invoker id
         * @return this builder
         */
        public EntityBuilder withInvoker(String extensionName, String invokerId) {

            Map<String, Object> invoker = new LinkedHashMap<>();
            invoker.put("extensionName", extensionName);
            invoker.put("invokerId", invokerId);
            invoker.put("invokerName", extensionName);
            invokers.add(invoker);
            return this;
        }

        /**
         * Returns the assembled entity descriptor.
         *
         * @return the entity map
         */
        public Map<String, Object> build() {

            entity.put("fieldsProperties", fields);
            entity.put("invokers", invokers);
            if (catalogEntity) {
                entity.put("isCatalogEntity", true);
            }
            return entity;
        }
    }
}
