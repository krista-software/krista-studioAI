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

import java.util.Map;

public class KristaFieldTypeMap {

    public static final Map<String, String> KRISTA_FIELD_MAP = Map.ofEntries(
            Map.entry("Text", "com.krista.fields.Text"),
            Map.entry("Paragraph", "com.krista.fields.Paragraph"),
            Map.entry("ProperNoun", "com.krista.fields.ProperNoun"),
            Map.entry("Person", "com.krista.fields.Person"),
            Map.entry("Identifier", "com.krista.fields.Identifier"),
            Map.entry("RichText", "com.krista.fields.RichText"),
            Map.entry("PickOne", "com.krista.fields.PickOne"),
            Map.entry("Switch", "com.krista.fields.Switch"),
            Map.entry("Label", "com.krista.fields.Label"),
            Map.entry("Checkboxes", "com.krista.fields.Checkboxes"),
            Map.entry("PickList", "com.krista.fields.Checkboxes"),
            Map.entry("Phone", "com.krista.fields.Phone"),
            Map.entry("Email", "com.krista.fields.Email"),
            Map.entry("Rating", "com.krista.fields.Rating"),
            Map.entry("Calculation", "com.krista.fields.Calculation"),
            Map.entry("File", "com.krista.fields.File"),
            Map.entry("Camera", "com.krista.fields.Camera"),
            Map.entry("Number", "com.krista.fields.Number"),
            Map.entry("Currency", "com.krista.fields.Currency"),
            Map.entry("Percentage", "com.krista.fields.Percentage"),
            Map.entry("Unit", "com.krista.fields.Unit"),
            Map.entry("Street", "com.krista.fields.Street"),
            Map.entry("Street2", "com.krista.fields.Street2"),
            Map.entry("City", "com.krista.fields.City"),
            Map.entry("State", "com.krista.fields.State"),
            Map.entry("PostalCode", "com.krista.fields.PostalCode"),
            Map.entry("Country", "com.krista.fields.Country"),
            Map.entry("DateRange", "com.krista.fields.DateRange"),
            Map.entry("Date", "com.krista.fields.Date"),
            Map.entry("Time", "com.krista.fields.Time"),
            Map.entry("Location", "com.krista.fields.Location"),
            Map.entry("DateTimeRange", "com.krista.fields.DateTimeRange"),
            Map.entry("Address", "com.krista.fields.Address"),
            Map.entry("List", "com.krista.fields.List"),
            Map.entry("Entity", "com.krista.fields.Entity"),
            Map.entry("EntityReference", "com.krista.fields.EntityReference"),
            Map.entry("MultiField", "com.krista.fields.MultiField"),
            Map.entry("Composite", "com.krista.fields.Composite"),
            Map.entry("Stream", "com.krista.fields.Stream"),
            Map.entry("Account","com.krista.fields.entity.system.Account")
    );

    public static final Map<String, String> YIELD_MAP = Map.ofEntries(
            Map.entry("Text", "Text"),
            Map.entry("Paragraph", "Text"),
            Map.entry("ProperNoun", "Text"),
            Map.entry("Person", "Text"),
            Map.entry("Identifier", "Text"),
            Map.entry("RichText", "Text"),
            Map.entry("PickOne", "Text"),
            Map.entry("Switch", "Boolean"),
            Map.entry("Label", "Text"),
            Map.entry("Checkboxes", "Text[]"),
            Map.entry("PickList", "Text[]"),
            Map.entry("Phone", "com.krista.net.model.fieldschemas.PhoneNumber"),
            Map.entry("Email", "Text"),
            Map.entry("Rating", "Integer"),
            Map.entry("Calculation", "?"),
            Map.entry("File", "com.krista.net.model.fieldschemas.File[]"),
            Map.entry("Camera", "com.krista.net.model.fieldschemas.Image"),
            Map.entry("Number", "Double"),
            Map.entry("Currency", "Double"),
            Map.entry("Percentage", "Double"),
            Map.entry("Unit", "Double"),
            Map.entry("Street", "Text"),
            Map.entry("Street2", "Text"),
            Map.entry("City", "Text"),
            Map.entry("State", "Text"),
            Map.entry("PostalCode", "Text"),
            Map.entry("Country", "Text"),
            Map.entry("DateRange", "com.krista.net.model.fieldschemas.DateRange"),
            Map.entry("Date", "Long"),
            Map.entry("Time", "Long"),
            Map.entry("DateTime", "Long"),
            Map.entry("Location", "com.krista.net.model.fieldschemas.Location"),
            Map.entry("DateTimeRange", "com.krista.net.model.fieldschemas.DateTimeRange"),
            Map.entry("Address", "com.krista.net.model.fieldschemas.Address"),
            Map.entry("Account", "com.krista.entity.system.Account"),
            Map.entry("List", "?[]"),
            Map.entry("Entity", "?"),
            Map.entry("EntityReference", "?"),
            Map.entry("MultiField", "Map<?, ?>"),
            Map.entry("Composite", "?"),
            Map.entry("Stream", "?")
    );
}
