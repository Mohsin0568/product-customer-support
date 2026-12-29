package com.systa.product.ingest;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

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
 * Runs the orchestration with the full Spring context: the real PDF and Markdown fixture folders and the
 * FAQ and products collections of an embedded mongod process.
 */
@SpringBootTest
class IngestOrchestrationIntegrationTest {

	private static final TransitionWalker.ReachedState<RunningMongodProcess> MONGOD =
			Mongod.instance().start(Version.V7_0_12);

	private static final IngestedDocument PDF_DOCUMENT = new IngestedDocument(
			"Return policy: items can be returned within 30 days.\n", Map.of("fileName", "returns-policy.pdf"));
	private static final IngestedDocument MARKDOWN_DOCUMENT = new IngestedDocument(
			"# FAQ\n\nHow do I reset my password?\n", Map.of("fileName", "faq.md"));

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
	private IngestOrchestration orchestration;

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
	@DisplayName("Builds every source in PDF, Markdown, FAQ, products order, from fixtures and the database")
	void ingest_allSources_returnsEveryDocumentInSourceOrder() {
		seedFaq();
		seedProduct();

		List<IngestedDocument> result = orchestration.ingest();

		assertThat(result).containsExactly(
				PDF_DOCUMENT,
				MARKDOWN_DOCUMENT,
				faqDocument(),
				productDocument());
	}

	@Test
	@DisplayName("Builds only the named PDF file")
	void ingest_pdfSourceWithFileName_returnsThatFileOnly() {
		List<IngestedDocument> result = orchestration.ingest(IngestSource.PDF, "returns-policy.pdf");

		assertThat(result).containsExactly(PDF_DOCUMENT);
	}

	@Test
	@DisplayName("Builds only the named Markdown file and ignores other files in its folder")
	void ingest_markdownSourceWithFileName_returnsThatFileOnly() {
		List<IngestedDocument> result = orchestration.ingest(IngestSource.MARKDOWN, "faq.md");

		assertThat(result).containsExactly(MARKDOWN_DOCUMENT);
	}

	@Test
	@DisplayName("Builds every record of the FAQ collection when the name is its collection name")
	void ingest_faqSourceWithCollectionName_returnsFaqRecordsOnly() {
		seedFaq();
		seedProduct();

		List<IngestedDocument> result = orchestration.ingest(IngestSource.FAQ, "faq");

		assertThat(result).containsExactly(faqDocument());
	}

	@Test
	@DisplayName("Builds every record of the products collection when the name is its collection name")
	void ingest_productsSourceWithCollectionName_returnsProductRecordsOnly() {
		seedFaq();
		seedProduct();

		List<IngestedDocument> result = orchestration.ingest(IngestSource.PRODUCTS, "products");

		assertThat(result).containsExactly(productDocument());
	}

	@Test
	@DisplayName("Rejects a file name that is not in the configured PDF folder")
	void ingest_pdfSourceWithMissingFile_isRejected() {
		assertThatThrownBy(() -> orchestration.ingest(IngestSource.PDF, "missing.pdf"))
				.isInstanceOf(IllegalArgumentException.class)
				.hasMessageStartingWith("Not a regular file (missing, or a symbolic link): ");
	}

	@Test
	@DisplayName("Rejects a collection name that does not match the source")
	void ingest_faqSourceWithProductsName_isRejected() {
		assertThatThrownBy(() -> orchestration.ingest(IngestSource.FAQ, "products"))
				.isInstanceOf(IllegalArgumentException.class)
				.hasMessage("Unknown collection for FAQ: products, expected faq");
	}

	private void seedFaq() {
		faqRepository.save(FaqEntity.builder()
				.faqId("FAQ-001")
				.category("account")
				.question("How do I reset my password?")
				.answer("Use the reset link on the login page.")
				.build());
	}

	private void seedProduct() {
		productRepository.save(ProductEntity.builder()
				.sku("TB-10")
				.name("Systa Tab 10")
				.category("tablets")
				.priceUsd(329.0)
				.build());
	}

	private static IngestedDocument faqDocument() {
		return new IngestedDocument("""
				id: FAQ-001
				category: account
				question: How do I reset my password?
				answer: Use the reset link on the login page.""",
				Map.of("collectionName", "faq", "category", "account"));
	}

	private static IngestedDocument productDocument() {
		return new IngestedDocument("""
				sku: TB-10
				name: Systa Tab 10
				category: tablets
				price_usd: 329.0""",
				Map.of("collectionName", "products", "category", "tablets"));
	}
}
