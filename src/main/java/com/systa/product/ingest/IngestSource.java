package com.systa.product.ingest;

/**
 * The kinds of knowledge-base source that can be ingested. The name passed with a source is a file name
 * for {@link #PDF} and {@link #MARKDOWN}, and the collection name for {@link #FAQ} and {@link #PRODUCTS}.
 */
public enum IngestSource {
	PDF,
	MARKDOWN,
	FAQ,
	PRODUCTS
}
