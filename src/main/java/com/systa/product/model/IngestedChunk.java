package com.systa.product.model;

import java.util.Map;
import java.util.Objects;

/**
 * A piece of an {@link IngestedDocument}, sized for embedding. A chunk carries the file name or
 * collection name of its source in metadata, as {@link IngestedDocument} does, plus the keys below.
 *
 * @param id       a stable identifier built from the source and the chunk's position, so that
 *                 re-ingesting the same source replaces its chunks instead of duplicating them
 * @param text     the text of the chunk
 * @param metadata descriptive key/value pairs, such as {@link #METADATA_CHUNK_INDEX}
 */
public record IngestedChunk(String id, String text, Map<String, String> metadata) {

	/** Position of the chunk within its source, starting at 0. */
	public static final String METADATA_CHUNK_INDEX = "chunkIndex";

	/** Kind of source the chunk came from: "pdf", "markdown", "faq" or "products". */
	public static final String METADATA_SOURCE_TYPE = "sourceType";

	/** Page of a PDF the chunk came from, starting at 1. */
	public static final String METADATA_PAGE_NUMBER = "pageNumber";

	/** Heading path a Markdown chunk sits under, such as "Returns > Refunds". */
	public static final String METADATA_HEADING_PATH = "headingPath";

	/** Business id of the FAQ or product record the chunk came from. */
	public static final String METADATA_RECORD_ID = "recordId";

	public IngestedChunk {
		Objects.requireNonNull(id, "id must not be null");
		if (id.isBlank()) {
			throw new IllegalArgumentException("id must not be blank");
		}
		Objects.requireNonNull(text, "text must not be null");
		metadata = Map.copyOf(Objects.requireNonNull(metadata, "metadata must not be null"));
	}
}
