package com.systa.product.chunk.config;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class ChunkPropertiesTest {

	@Test
	@DisplayName("Accepts the lowest allowed settings")
	void constructor_lowestValues_areAccepted() {
		ChunkProperties properties = new ChunkProperties(1, 0, 1);

		assertThat(properties).isEqualTo(new ChunkProperties(1, 0, 1));
	}

	@Test
	@DisplayName("Accepts the highest allowed settings")
	void constructor_highestValues_areAccepted() {
		ChunkProperties properties = new ChunkProperties(8192, 99, 10);

		assertThat(properties).isEqualTo(new ChunkProperties(8192, 99, 10));
	}

	@Test
	@DisplayName("Rejects a chunk size of zero")
	void constructor_zeroMaxTokens_isRejected() {
		assertThatThrownBy(() -> new ChunkProperties(0, 15, 4))
				.isInstanceOf(IllegalArgumentException.class)
				.hasMessage("ingest.chunk.max-tokens must be from 1 to 8192: 0");
	}

	@Test
	@DisplayName("Rejects a chunk size above the allowed maximum")
	void constructor_maxTokensAboveLimit_isRejected() {
		assertThatThrownBy(() -> new ChunkProperties(8193, 15, 4))
				.isInstanceOf(IllegalArgumentException.class)
				.hasMessage("ingest.chunk.max-tokens must be from 1 to 8192: 8193");
	}

	@Test
	@DisplayName("Rejects a very large chunk size, such as Integer.MAX_VALUE")
	void constructor_integerMaxValueMaxTokens_isRejected() {
		assertThatThrownBy(() -> new ChunkProperties(Integer.MAX_VALUE, 15, 4))
				.isInstanceOf(IllegalArgumentException.class)
				.hasMessage("ingest.chunk.max-tokens must be from 1 to 8192: " + Integer.MAX_VALUE);
	}

	@Test
	@DisplayName("Rejects an overlap of 100 percent or more")
	void constructor_overlapOf100_isRejected() {
		assertThatThrownBy(() -> new ChunkProperties(400, 100, 4))
				.isInstanceOf(IllegalArgumentException.class)
				.hasMessage("ingest.chunk.overlap-percent must be from 0 to 99: 100");
	}

	@Test
	@DisplayName("Rejects a negative overlap")
	void constructor_negativeOverlap_isRejected() {
		assertThatThrownBy(() -> new ChunkProperties(400, -1, 4))
				.isInstanceOf(IllegalArgumentException.class)
				.hasMessage("ingest.chunk.overlap-percent must be from 0 to 99: -1");
	}

	@Test
	@DisplayName("Rejects a characters-per-token value of zero")
	void constructor_zeroCharsPerToken_isRejected() {
		assertThatThrownBy(() -> new ChunkProperties(400, 15, 0))
				.isInstanceOf(IllegalArgumentException.class)
				.hasMessage("ingest.chunk.chars-per-token must be from 1 to 10: 0");
	}

	@Test
	@DisplayName("Rejects a characters-per-token value above the allowed maximum")
	void constructor_charsPerTokenAboveLimit_isRejected() {
		assertThatThrownBy(() -> new ChunkProperties(400, 15, 11))
				.isInstanceOf(IllegalArgumentException.class)
				.hasMessage("ingest.chunk.chars-per-token must be from 1 to 10: 11");
	}

	@Test
	@DisplayName("Rejects a very large characters-per-token value, such as Integer.MAX_VALUE")
	void constructor_integerMaxValueCharsPerToken_isRejected() {
		assertThatThrownBy(() -> new ChunkProperties(400, 15, Integer.MAX_VALUE))
				.isInstanceOf(IllegalArgumentException.class)
				.hasMessage("ingest.chunk.chars-per-token must be from 1 to 10: " + Integer.MAX_VALUE);
	}
}
