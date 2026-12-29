package com.systa.product.chunk;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.systa.product.chunk.config.ChunkProperties;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class TokenEstimatorTest {

	private final TokenEstimator estimator = new TokenEstimator(new ChunkProperties(400, 15, 4));

	@Test
	@DisplayName("Counts an empty text as zero tokens")
	void countTokens_emptyText_isZero() {
		assertThat(estimator.countTokens("")).isZero();
	}

	@Test
	@DisplayName("Counts a text of exactly one token's worth of characters as one token")
	void countTokens_exactlyOneTokenOfCharacters_isOne() {
		assertThat(estimator.countTokens("abcd")).isEqualTo(1);
	}

	@Test
	@DisplayName("Rounds a partial token up, so one extra character adds a token")
	void countTokens_oneCharacterOverATokenBoundary_roundsUp() {
		assertThat(estimator.countTokens("abcde")).isEqualTo(2);
	}

	@Test
	@DisplayName("Uses the configured characters per token")
	void countTokens_customCharsPerToken_usesThatRatio() {
		TokenEstimator threePerToken = new TokenEstimator(new ChunkProperties(400, 15, 3));

		assertThat(threePerToken.countTokens("abcdefg")).isEqualTo(3);
	}

	@Test
	@DisplayName("Counts a long text at the highest allowed ratio without overflowing")
	void countTokens_longTextAtHighestRatio_isExact() {
		TokenEstimator tenPerToken = new TokenEstimator(new ChunkProperties(400, 15, 10));

		assertThat(tenPerToken.countTokens("x".repeat(1_000_001))).isEqualTo(100_001);
	}

	@Test
	@DisplayName("Rejects a null text")
	void countTokens_nullText_isRejected() {
		assertThatThrownBy(() -> estimator.countTokens(null))
				.isInstanceOf(NullPointerException.class)
				.hasMessage("text must not be null");
	}
}
