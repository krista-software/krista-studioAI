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

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.IOException;
import java.util.concurrent.Callable;

/**
 * Simple retry helper for transient LLM API failures (429, 5xx, timeouts).
 * Retries once with exponential backoff before giving up.
 *
 * <p>All public methods are thread-safe and safe to call from virtual threads.
 */
public class LLMRetryHelper {

    private static final Logger LOGGER = LoggerFactory.getLogger(LLMRetryHelper.class);

    private static final int MAX_RETRIES = 1;
    private static final long BASE_DELAY_MS = 2000;

    private LLMRetryHelper() {
        // Utility class — not instantiable
    }

    /**
     * Executes the given callable with a single retry on transient failures.
     * Retries on {@link IOException} whose message indicates a rate limit,
     * server error, or timeout.  Non-{@code IOException} exceptions are
     * wrapped and rethrown without retry.
     *
     * @param action        the HTTP operation to execute
     * @param operationName human-readable name used in log messages
     * @param <T>           the return type of the operation
     * @return the result of the operation
     * @throws IOException if the operation fails on all attempts
     */
    public static <T> T executeWithRetry(Callable<T> action, String operationName) throws IOException {
        IOException lastException = null;
        for (int attempt = 0; attempt <= MAX_RETRIES; attempt++) {
            try {
                return action.call();
            } catch (IOException e) {
                lastException = e;
                if (attempt < MAX_RETRIES && isRetryable(e)) {
                    long delay = BASE_DELAY_MS * (1L << attempt);
                    LOGGER.warn("[RETRY] {} failed (attempt {}), retrying in {}ms: {}",
                            operationName, attempt + 1, delay, e.getMessage());
                    sleepUninterruptibly(delay, operationName, e);
                } else if (attempt >= MAX_RETRIES) {
                    LOGGER.error("[RETRY] {} failed after {} attempts: {}",
                            operationName, attempt + 1, e.getMessage());
                }
            } catch (Exception e) {
                // Non-IOException — don't retry; wrap and rethrow immediately
                throw new IOException("Non-retryable error in " + operationName + ": " + e.getMessage(), e);
            }
        }
        throw lastException;
    }

    /**
     * Sleeps for {@code delayMs} milliseconds, propagating an interrupt as an
     * {@link IOException} so callers do not need to handle {@link InterruptedException}.
     */
    private static void sleepUninterruptibly(long delayMs, String operationName,
                                             IOException cause) throws IOException {
        try {
            Thread.sleep(delayMs);
        } catch (InterruptedException ie) {
            Thread.currentThread().interrupt();
            throw new IOException("Retry interrupted for " + operationName, cause);
        }
    }

    /**
     * Returns {@code true} when the exception message suggests a transient
     * condition that is worth retrying (rate limits, server errors, timeouts).
     *
     * @param e the exception to inspect
     * @return whether a retry should be attempted
     */
    private static boolean isRetryable(IOException e) {
        String msg = e.getMessage();
        if (msg == null) {
            return true; // Unknown I/O error — worth one retry
        }
        return msg.contains("Rate limited") || msg.contains("429")
                || msg.contains("timeout") || msg.contains("timed out")
                || msg.contains("500") || msg.contains("502")
                || msg.contains("503") || msg.contains("504");
    }
}
