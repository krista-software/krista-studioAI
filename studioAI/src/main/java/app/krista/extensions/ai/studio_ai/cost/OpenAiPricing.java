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

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.Map;

/**
 * OpenAI list prices in USD per million tokens, keyed by model.
 *
 * <p>Figures are the <strong>standard tier, short-context</strong> column of the OpenAI pricing
 * page as of 2026-08-03. Long-context requests are billed at roughly double these rates; the cost
 * tracker has no notion of context tiers, so jobs that cross the long-context threshold are
 * under-reported. Batch and Flex tiers are cheaper and likewise not modelled.
 *
 * <p>OpenAI charges nothing for cache writes on the {@code gpt-5.4} family, which is why there is
 * no cache-write rate here — {@code LLMCostTracker} keeps cacheWrite cost at zero for OpenAI.
 *
 * <p>This class is stateless and thread-safe.
 */
public final class OpenAiPricing {

    private static final Logger LOGGER = LoggerFactory.getLogger(OpenAiPricing.class);

    /**
     * Per-million-token rates for a single model.
     *
     * @param input       price per 1M non-cached input tokens
     * @param cachedInput price per 1M cached input tokens
     * @param output      price per 1M output tokens
     */
    public record Rate(double input, double cachedInput, double output) {
    }

    private static final Map<String, Rate> RATES = Map.of(
            "gpt-5.4-mini", new Rate(0.75, 0.075, 4.50),
            "gpt-5.4-nano", new Rate(0.20, 0.02, 1.25),
            "gpt-5.4-pro", new Rate(30.00, 30.00, 180.00),
            "gpt-5.4", new Rate(2.50, 0.25, 15.00),
            "gpt-5.5", new Rate(5.00, 0.50, 30.00));

    /**
     * Applied to models absent from {@link #RATES}. Deliberately the priciest model in regular use
     * so an unrecognised model over-reports rather than silently under-reports spend.
     */
    private static final Rate FALLBACK = RATES.get("gpt-5.4");

    private OpenAiPricing() {
    }

    /**
     * Resolves rates for the given model name, tolerating dated snapshot suffixes such as
     * {@code gpt-5.4-mini-2026-06-01} by matching the longest known model prefix.
     *
     * @param model the model name reported by the API; {@code null} yields {@link #FALLBACK}
     * @return the matching rates, never {@code null}
     */
    public static Rate forModel(String model) {

        if (model == null || model.isBlank()) {
            return FALLBACK;
        }
        Rate best = null;
        int bestLength = -1;
        for (Map.Entry<String, Rate> entry : RATES.entrySet()) {

            String name = entry.getKey();
            if (model.startsWith(name) && name.length() > bestLength) {
                best = entry.getValue();
                bestLength = name.length();
            }
        }
        if (best == null) {
            LOGGER.warn("[COST] No pricing for OpenAI model '{}'; falling back to gpt-5.4 rates", model);
            return FALLBACK;
        }
        return best;
    }
}
