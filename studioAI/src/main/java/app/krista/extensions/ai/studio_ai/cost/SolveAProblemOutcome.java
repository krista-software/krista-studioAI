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

import app.krista.extension.executor.ExtensionResponse;

/**
 * Immutable result returned by the Solve A Problem service to its telemetry-aware caller.
 *
 * <p>Carries the platform-facing {@link ExtensionResponse} alongside two telemetry-only
 * fields that the helper needs to populate the {@code solve-a-problem} SigNoz log:
 * the execution path the service took, and the confidence score parsed from the LLM
 * response (or 0.0 if the response did not include one).
 *
 * @param response        the platform-facing extension response, never {@code null} on success
 * @param executionPath   one of {@code NORMAL}, {@code NORMAL_WITH_IMAGES}, {@code LARGE_INPUT}
 * @param confidenceScore confidence score parsed from the LLM JSON response (default 0.0)
 * @param rawOutput       the raw LLM response JSON (before script execution), used to capture the
 *                        model's {@code outputVariables} for eval; {@code null} on error paths
 * @param technicalError  the root-cause message behind a failure, for telemetry only. The
 *                        platform-facing {@code response} deliberately carries a generic message,
 *                        so without this the real reason never reaches SigNoz. {@code null} on
 *                        success and whenever no root cause could be resolved.
 */
public record SolveAProblemOutcome(
        ExtensionResponse response,
        String executionPath,
        double confidenceScore,
        String rawOutput,
        String technicalError
) {

    /**
     * Convenience constructor for successful paths, where there is no root-cause message.
     */
    public SolveAProblemOutcome(ExtensionResponse response, String executionPath,
                                double confidenceScore, String rawOutput) {
        this(response, executionPath, confidenceScore, rawOutput, null);
    }

    /**
     * Convenience constructor for paths with no raw LLM output to capture (errors, validation
     * failures). Delegates to the canonical constructor with {@code rawOutput = null}.
     */
    public SolveAProblemOutcome(ExtensionResponse response, String executionPath, double confidenceScore) {
        this(response, executionPath, confidenceScore, null, null);
    }

    /** Execution path: single text LLM call, no images, no large-input handler. */
    public static final String PATH_NORMAL = "NORMAL";

    /** Execution path: image-aware LLM call (vision model), no large-input handler. */
    public static final String PATH_NORMAL_WITH_IMAGES = "NORMAL_WITH_IMAGES";

    /** Execution path: routed through {@code LargeInputHandler} for size-bound inputs. */
    public static final String PATH_LARGE_INPUT = "LARGE_INPUT";
}
