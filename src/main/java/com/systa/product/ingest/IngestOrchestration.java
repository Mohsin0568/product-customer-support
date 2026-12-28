package com.systa.product.ingest;

import java.util.List;
import java.util.Objects;
import java.util.stream.Stream;

import com.systa.product.ingest.entity.FaqEntity;
import com.systa.product.ingest.entity.ProductEntity;
import com.systa.product.model.IngestedDocument;
import org.springframework.stereotype.Service;

/**
 * Builds the documents for the knowledge base from every source, or from one named source.
 */
@Service
public class IngestOrchestration {

	private final IngestionService ingestionService;
	private final MongoIngestionService mongoIngestionService;

	public IngestOrchestration(IngestionService ingestionService, MongoIngestionService mongoIngestionService) {
		this.ingestionService = ingestionService;
		this.mongoIngestionService = mongoIngestionService;
	}

	/**
	 * Builds the documents for every source: the PDF folder, the Markdown folder, the FAQ collection and
	 * the products collection, in that order.
	 *
	 * @return every document, grouped by source in that order
	 */
	public List<IngestedDocument> ingest() {
		return Stream.of(
						ingestionService.ingestPdfDocuments(),
						ingestionService.ingestMarkdownDocuments(),
						mongoIngestionService.ingestFaqDocuments(),
						mongoIngestionService.ingestProductDocuments())
				.flatMap(List::stream)
				.toList();
	}

	/**
	 * Builds the documents for one named source.
	 *
	 * @param source the kind of source
	 * @param name   the file name for {@link IngestSource#PDF} or {@link IngestSource#MARKDOWN}, or the
	 *               collection name for {@link IngestSource#FAQ} or {@link IngestSource#PRODUCTS}
	 * @return the documents for that source
	 * @throws IllegalArgumentException if the name does not match the source, or a file name is invalid
	 */
	public List<IngestedDocument> ingest(IngestSource source, String name) {
		Objects.requireNonNull(source, "source must not be null");
		Objects.requireNonNull(name, "name must not be null");
		return switch (source) {
			case PDF -> ingestionService.ingestPdfFile(name);
			case MARKDOWN -> ingestionService.ingestMarkdownFile(name);
			case FAQ -> {
				requireCollectionName(source, name, FaqEntity.COLLECTION);
				yield mongoIngestionService.ingestFaqDocuments();
			}
			case PRODUCTS -> {
				requireCollectionName(source, name, ProductEntity.COLLECTION);
				yield mongoIngestionService.ingestProductDocuments();
			}
		};
	}

	private static void requireCollectionName(IngestSource source, String name, String collection) {
		if (!collection.equals(name)) {
			throw new IllegalArgumentException(
					"Unknown collection for " + source + ": " + name + ", expected " + collection);
		}
	}
}
