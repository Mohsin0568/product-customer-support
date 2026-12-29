package com.systa.product.model;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class IngestedChunkTest {

	@Test
	@DisplayName("Keeps the id, text and metadata it was built with")
	void constructor_validArguments_keepsAllFields() {
		IngestedChunk chunk = new IngestedChunk("returns-policy.pdf#0", "Return policy: 30 days.",
				Map.of("fileName", "returns-policy.pdf", "chunkIndex", "0", "pageNumber", "1"));

		assertThat(chunk).isEqualTo(new IngestedChunk("returns-policy.pdf#0", "Return policy: 30 days.",
				Map.of("fileName", "returns-policy.pdf", "chunkIndex", "0", "pageNumber", "1")));
	}

	@Test
	@DisplayName("Copies the metadata, so changing the source map afterwards does not change the chunk")
	void constructor_mutableMetadataMap_isCopied() {
		Map<String, String> source = new HashMap<>();
		source.put("chunkIndex", "0");
		IngestedChunk chunk = new IngestedChunk("faq:FAQ-001#0", "Is shipping free?", source);

		source.put("chunkIndex", "9");

		assertThat(chunk).isEqualTo(new IngestedChunk("faq:FAQ-001#0", "Is shipping free?",
				Map.of("chunkIndex", "0")));
	}

	@Test
	@DisplayName("Rejects metadata that cannot be changed through the chunk")
	void metadata_isUnmodifiable() {
		IngestedChunk chunk = new IngestedChunk("faq:FAQ-001#0", "Is shipping free?", Map.of());

		assertThatThrownBy(() -> chunk.metadata().put("chunkIndex", "0"))
				.isInstanceOf(UnsupportedOperationException.class);
	}

	@Test
	@DisplayName("Rejects a null id")
	void constructor_nullId_isRejected() {
		assertThatThrownBy(() -> new IngestedChunk(null, "text", Map.of()))
				.isInstanceOf(NullPointerException.class)
				.hasMessage("id must not be null");
	}

	@Test
	@DisplayName("Rejects a blank id")
	void constructor_blankId_isRejected() {
		assertThatThrownBy(() -> new IngestedChunk("   ", "text", Map.of()))
				.isInstanceOf(IllegalArgumentException.class)
				.hasMessage("id must not be blank");
	}

	@Test
	@DisplayName("Rejects a null text")
	void constructor_nullText_isRejected() {
		assertThatThrownBy(() -> new IngestedChunk("id#0", null, Map.of()))
				.isInstanceOf(NullPointerException.class)
				.hasMessage("text must not be null");
	}

	@Test
	@DisplayName("Rejects null metadata")
	void constructor_nullMetadata_isRejected() {
		assertThatThrownBy(() -> new IngestedChunk("id#0", "text", null))
				.isInstanceOf(NullPointerException.class)
				.hasMessage("metadata must not be null");
	}

	@Test
	@DisplayName("Defines the chunk metadata keys that downstream code relies on")
	void metadataKeys_haveStableNames() {
		assertThat(List.of(
				IngestedChunk.METADATA_CHUNK_INDEX,
				IngestedChunk.METADATA_SOURCE_TYPE,
				IngestedChunk.METADATA_PAGE_NUMBER,
				IngestedChunk.METADATA_HEADING_PATH,
				IngestedChunk.METADATA_RECORD_ID))
				.containsExactly("chunkIndex", "sourceType", "pageNumber", "headingPath", "recordId");
	}
}
