package com.systa.product.ingest;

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
 * Each record becomes one {@link IngestedDocument}, with its collection name in metadata.
 */
@Service
public class MongoIngestionService {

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
						Map.of(IngestedDocument.METADATA_COLLECTION_NAME, FaqEntity.COLLECTION)))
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
						Map.of(IngestedDocument.METADATA_COLLECTION_NAME, ProductEntity.COLLECTION)))
				.toList();
	}
}
