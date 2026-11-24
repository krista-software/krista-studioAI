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

package app.krista.extensions.ai.studio_ai.cost;

import app.krista.extension.executor.Invoker;
import app.krista.extensions.ai.studio_ai.constants.Constants;
import app.krista.ksdk.workspace.Workspace;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.Locale;

/**
 * Immutable snapshot of workspace and invoker identity strings captured at the entry point
 * of a content-generation request.
 *
 * <p>Extracting these values once — on the request thread where {@link Workspace} and
 * {@link Invoker} are accessible — allows downstream service methods and telemetry helpers
 * to remain simple, taking only serialisable strings instead of platform objects.
 *
 * @param workspaceId   workspace identifier, or {@code null} if unavailable
 * @param workspaceName workspace display name, or {@code null} if unavailable
 * @param invokerId     invoker identifier, or {@code null} if unavailable
 * @param invokerName   invoker display name, or {@code null} if unavailable
 * @param provider      primary LLM provider name, upper-cased ("CLAUDE", "OPENAI"), or {@code null} if unavailable
 */
public record ContentGenerationContext(
        String workspaceId,
        String workspaceName,
        String invokerId,
        String invokerName,
        String provider
) {

    private static final Logger LOGGER = LoggerFactory.getLogger(ContentGenerationContext.class);

    /**
     * Extracts identity strings from platform objects, tolerating any exception.
     * If a field cannot be read the corresponding slot is {@code null} and generation
     * continues normally — telemetry will simply have an absent attribute.
     *
     * @param invoker   the extension self-invoker; may be {@code null}
     * @param workspace the workspace; may be {@code null}
     * @return a fully-populated (though possibly null-slotted) context snapshot
     */
    public static ContentGenerationContext from(Invoker invoker, Workspace workspace) {

        String wsId = safeGet(() -> workspace != null ? workspace.getWorkspaceId() : null,
                "workspaceId");
        String wsName = safeGet(() -> workspace != null ? workspace.getWorkspaceName() : null,
                "workspaceName");
        String invId = safeGet(() -> invoker != null ? invoker.getInvokerId() : null,
                "invokerId");
        String invName = safeGet(() -> invoker != null ? invoker.getInvokerName() : null,
                "invokerName");
        String prov = safeGet(() -> resolvePrimaryProvider(invoker), "provider");

        return new ContentGenerationContext(wsId, wsName, invId, invName, prov);
    }

    // ---------------------------------------------------------------------------
    // Private helpers
    // ---------------------------------------------------------------------------

    private static String resolvePrimaryProvider(Invoker invoker) {
        if (invoker == null || invoker.getAttributes() == null) {
            return null;
        }
        Object primaryLlm = invoker.getAttributes().get(Constants.PRIMARY_LLM);
        if (primaryLlm == null) {
            return null;
        }
        return primaryLlm.toString().toUpperCase(Locale.ROOT);
    }

    @FunctionalInterface
    private interface StringSupplier {
        String get() throws Exception;
    }

    private static String safeGet(StringSupplier supplier, String fieldName) {
        try {
            return supplier.get();
        } catch (Exception e) {
            LOGGER.debug("[TELEMETRY] Could not extract {} for telemetry: {}", fieldName, e.getMessage());
            return null;
        }
    }
}
