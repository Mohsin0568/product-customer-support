package com.systa.product.ingest.chunk;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;

/**
 * Settings for splitting ingested documents into chunks, read from {@code ingest.chunk}.
 *
 * @param maxTokens      the largest chunk size, in estimated tokens; from 1 to {@value #MAX_TOKENS_LIMIT}
 * @param overlapPercent how much each chunk repeats the end of the previous one, as a percentage of
 *                       {@code maxTokens}; from 0 to 99
 * @param charsPerToken  the estimate used to count tokens, in characters per token; from 1 to
 *                       {@value #CHARS_PER_TOKEN_LIMIT}
 */
@ConfigurationProperties("ingest.chunk")
public record ChunkProperties(
		@DefaultValue("400") int maxTokens,
		@DefaultValue("15") int overlapPercent,
		@DefaultValue("4") int charsPerToken) {

	/** The largest allowed chunk size, in estimated tokens. */
	public static final int MAX_TOKENS_LIMIT = 8192;

	/** The largest allowed characters-per-token estimate. */
	public static final int CHARS_PER_TOKEN_LIMIT = 10;

	public ChunkProperties {
		if (maxTokens < 1 || maxTokens > MAX_TOKENS_LIMIT) {
			throw new IllegalArgumentException(
					"ingest.chunk.max-tokens must be from 1 to " + MAX_TOKENS_LIMIT + ": " + maxTokens);
		}
		if (overlapPercent < 0 || overlapPercent >= 100) {
			throw new IllegalArgumentException("ingest.chunk.overlap-percent must be from 0 to 99: " + overlapPercent);
		}
		if (charsPerToken < 1 || charsPerToken > CHARS_PER_TOKEN_LIMIT) {
			throw new IllegalArgumentException(
					"ingest.chunk.chars-per-token must be from 1 to " + CHARS_PER_TOKEN_LIMIT + ": " + charsPerToken);
		}
	}
}
