package com.systa.product.ingest;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

import com.systa.product.ingest.entity.FaqEntity;
import com.systa.product.ingest.entity.ProductEntity;
import com.systa.product.ingest.repository.FaqRepository;
import com.systa.product.ingest.repository.ProductRepository;
import com.systa.product.model.IngestedDocument;
import org.springframework.stereotype.Service;

/**
 * Ingests the FAQ and product collections of the MongoDB database through their repositories.
 * Each record becomes one {@link IngestedDocument}, with its collection name in metadata and,
 * when the record has one, its category.
 */
@Service
public class MongoIngestionService {

	private static final String METADATA_CATEGORY = "category";

	private final FaqRepository faqRepository;
	private final ProductRepository productRepository;

	public MongoIngestionService(FaqRepository faqRepository, ProductRepository productRepository) {
		this.faqRepository = faqRepository;
		this.productRepository = productRepository;
	}

	/**
	 * Reads every record of the FAQ collection.
	 *
	 * @return one document per FAQ record
	 */
	public List<IngestedDocument> ingestFaqDocuments() {
		return faqRepository.findAll().stream()
				.map(faq -> new IngestedDocument(faq.toText(),
						metadata(FaqEntity.COLLECTION, faq.getCategory())))
				.toList();
	}

	/**
	 * Reads every record of the products' collection.
	 *
	 * @return one document per product record
	 */
	public List<IngestedDocument> ingestProductDocuments() {
		return productRepository.findAll().stream()
				.map(product -> new IngestedDocument(product.toText(),
						metadata(ProductEntity.COLLECTION, product.getCategory())))
				.toList();
	}

	/**
	 * Builds the metadata for one record. The category key is left out when the record has no category,
	 * because {@code Map.of} rejects null values and one such record would otherwise fail the whole batch.
	 */
	private static Map<String, String> metadata(String collectionName, String category) {
		Map<String, String> metadata = new HashMap<>();
		metadata.put(IngestedDocument.METADATA_COLLECTION_NAME, collectionName);
		if (category != null) {
			metadata.put(METADATA_CATEGORY, category);
		}
		return metadata;
	}
}
