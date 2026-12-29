package com.systa.product.chunk;

import java.util.Objects;

import com.systa.product.chunk.config.ChunkProperties;
import org.springframework.stereotype.Component;

/**
 * Estimates how many tokens a text uses, from its length. The estimate is characters divided by
 * {@code ingest.chunk.chars-per-token}, rounded up, so it needs no tokenizer library.
 */
@Component
public class TokenEstimator {

	private final int charsPerToken;

	public TokenEstimator(ChunkProperties properties) {
		this.charsPerToken = properties.charsPerToken();
	}

	/**
	 * Counts the estimated tokens in a text.
	 *
	 * @param text the text to measure
	 * @return the estimated token count; 0 for an empty text
	 * @throws NullPointerException if {@code text} is null
	 */
	public int countTokens(String text) {
		Objects.requireNonNull(text, "text must not be null");
		return Math.ceilDiv(text.length(), charsPerToken);
	}
}
