package com.systa.product.ingest;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import com.systa.product.ingest.entity.FaqEntity;
import com.systa.product.ingest.entity.ProductEntity;
import com.systa.product.ingest.repository.FaqRepository;
import com.systa.product.ingest.repository.ProductRepository;
import com.systa.product.model.IngestedDocument;
import de.flapdoodle.embed.mongo.distribution.Version;
import de.flapdoodle.embed.mongo.transitions.Mongod;
import de.flapdoodle.embed.mongo.transitions.RunningMongodProcess;
import de.flapdoodle.reverse.TransitionWalker;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;

/**
 * Runs the MongoDB ingestion against an embedded mongod process, with the full Spring context
 * wired to it through the repositories. The database is started once for this class and stopped
 * after the last test.
 */
@SpringBootTest
class MongoIngestionServiceIntegrationTest {

	private static final TransitionWalker.ReachedState<RunningMongodProcess> MONGOD =
			Mongod.instance().start(Version.V7_0_12);

	@DynamicPropertySource
	static void mongoProperties(DynamicPropertyRegistry registry) {
		String address = MONGOD.current().getServerAddress().getHost()
				+ ":" + MONGOD.current().getServerAddress().getPort();
		registry.add("spring.mongodb.uri", () -> "mongodb://" + address + "/product_support_test");
	}

	@AfterAll
	static void stopMongo() {
		MONGOD.close();
	}

	@Autowired
	private MongoIngestionService service;

	@Autowired
	private FaqRepository faqRepository;

	@Autowired
	private ProductRepository productRepository;

	@BeforeEach
	void clearCollections() {
		faqRepository.deleteAll();
		productRepository.deleteAll();
	}

	@Test
	@DisplayName("Returns every FAQ record as text, in stored order, with the collection name")
	void ingestFaqDocuments_embeddedFaqCollection_returnsEveryRecordAsText() {
		faqRepository.save(FaqEntity.builder()
				.faqId("FAQ-001")
				.category("shipping")
				.question("Is shipping free?")
				.answer("Standard shipping is free on orders of $50 or more.")
				.build());
		faqRepository.save(FaqEntity.builder()
				.faqId("FAQ-004")
				.category("returns")
				.question("How long do I have to return an item?")
				.answer("You can return most items within 30 days of delivery.")
				.build());

		List<IngestedDocument> result = service.ingestFaqDocuments();

		assertThat(result).containsExactly(
				new IngestedDocument("""
						id: FAQ-001
						category: shipping
						question: Is shipping free?
						answer: Standard shipping is free on orders of $50 or more.""",
						Map.of("collectionName", "faq", "category", "shipping")),
				new IngestedDocument("""
						id: FAQ-004
						category: returns
						question: How long do I have to return an item?
						answer: You can return most items within 30 days of delivery.""",
						Map.of("collectionName", "faq", "category", "returns")));
	}

	@Test
	@DisplayName("Reads a stored product with nested warranty, specs and tags as text")
	void ingestProductDocuments_embeddedProductsCollection_rendersStoredProduct() {
		Map<String, Object> specs = new LinkedHashMap<>();
		specs.put("memory", "8 GB (not upgradeable)");
		specs.put("weight_kg", 1.2);
		productRepository.save(ProductEntity.builder()
				.sku("NB-13-AIR")
				.name("NovaBook 13 Air")
				.category("laptops")
				.priceUsd(899.0)
				.inStock(true)
				.warrantyMonths(12)
				.extendedWarranty(new ProductEntity.ExtendedWarranty("NovaCare+", 2, 119.0))
				.specs(specs)
				.tags(List.of("laptop", "student", "portable"))
				.description("A light and portable 13-inch laptop for students.")
				.build());

		List<IngestedDocument> result = service.ingestProductDocuments();

		assertThat(result).containsExactly(
				new IngestedDocument("""
						sku: NB-13-AIR
						name: NovaBook 13 Air
						category: laptops
						price_usd: 899.0
						in_stock: true
						warranty_months: 12
						extended_warranty.plan: NovaCare+
						extended_warranty.years: 2
						extended_warranty.price_usd: 119.0
						specs.memory: 8 GB (not upgradeable)
						specs.weight_kg: 1.2
						tags: laptop, student, portable
						description: A light and portable 13-inch laptop for students.""",
						Map.of("collectionName", "products", "category", "laptops")));
	}

	@Test
	@DisplayName("Ingests a product stored without a category, leaving the category key out of its metadata")
	void ingestProductDocuments_embeddedProductWithoutCategory_returnsDocumentWithoutCategoryKey() {
		productRepository.save(ProductEntity.builder()
				.sku("TB-10")
				.name("Systa Tab 10")
				.priceUsd(329.0)
				.build());

		List<IngestedDocument> result = service.ingestProductDocuments();

		assertThat(result).containsExactly(
				new IngestedDocument("""
						sku: TB-10
						name: Systa Tab 10
						price_usd: 329.0""",
						Map.of("collectionName", "products")));
	}

	@Test
	@DisplayName("Returns an empty list when the FAQ collection has no records")
	void ingestFaqDocuments_emptyFaqCollection_returnsEmptyList() {
		List<IngestedDocument> result = service.ingestFaqDocuments();

		assertThat(result).isEmpty();
	}
}
