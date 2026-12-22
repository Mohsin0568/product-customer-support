package com.systa.product.model;

import java.util.Map;
import java.util.Objects;

/**
 * A unit of content to be ingested into the RAG store.
 *
 * @param content  the text of the document
 * @param metadata descriptive key/value pairs, such as {@link #METADATA_FILE_NAME}
 */
public record IngestedDocument(String content, Map<String, String> metadata) {

	public static final String METADATA_FILE_NAME = "fileName";
	public static final String METADATA_COLLECTION_NAME = "collectionName";

	public IngestedDocument {
		Objects.requireNonNull(content, "content must not be null");
		metadata = Map.copyOf(Objects.requireNonNull(metadata, "metadata must not be null"));
	}
}
