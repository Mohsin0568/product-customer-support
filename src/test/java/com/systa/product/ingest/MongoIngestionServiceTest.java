package com.systa.product.ingest;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoMoreInteractions;
import static org.mockito.Mockito.when;

import java.util.List;
import java.util.Map;

import com.systa.product.ingest.entity.FaqEntity;
import com.systa.product.ingest.entity.ProductEntity;
import com.systa.product.ingest.repository.FaqRepository;
import com.systa.product.ingest.repository.ProductRepository;
import com.systa.product.model.IngestedDocument;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class MongoIngestionServiceTest {

	@Mock
	private FaqRepository faqRepository;

	@Mock
	private ProductRepository productRepository;

	@Test
	@DisplayName("Reads every FAQ record and returns it as a document with the FAQ collection name and category")
	void ingestFaqDocuments_readsEveryFaqRecordAsDocument() {
		MongoIngestionService service = new MongoIngestionService(faqRepository, productRepository);
		when(faqRepository.findAll()).thenReturn(List.of(
				FaqEntity.builder().faqId("FAQ-001").category("shipping").question("Is shipping free?").build()));

		List<IngestedDocument> result = service.ingestFaqDocuments();

		assertThat(result).containsExactly(
				new IngestedDocument("id: FAQ-001\ncategory: shipping\nquestion: Is shipping free?",
						Map.of("collectionName", "faq", "category", "shipping")));
		verify(faqRepository).findAll();
		verifyNoMoreInteractions(faqRepository, productRepository);
	}

	@Test
	@DisplayName("Reads every product record and returns it as a document with the products collection name and category")
	void ingestProductDocuments_readsEveryProductRecordAsDocument() {
		MongoIngestionService service = new MongoIngestionService(faqRepository, productRepository);
		when(productRepository.findAll()).thenReturn(List.of(
				ProductEntity.builder().sku("TB-10").name("Systa Tab 10").category("tablets").priceUsd(329.0).build()));

		List<IngestedDocument> result = service.ingestProductDocuments();

		assertThat(result).containsExactly(
				new IngestedDocument("sku: TB-10\nname: Systa Tab 10\ncategory: tablets\nprice_usd: 329.0",
						Map.of("collectionName", "products", "category", "tablets")));
		verify(productRepository).findAll();
		verifyNoMoreInteractions(faqRepository, productRepository);
	}

	@Test
	@DisplayName("Reads a FAQ record without a category and leaves the category key out of its metadata")
	void ingestFaqDocuments_recordWithoutCategory_omitsCategoryFromMetadata() {
		MongoIngestionService service = new MongoIngestionService(faqRepository, productRepository);
		when(faqRepository.findAll()).thenReturn(List.of(
				FaqEntity.builder().faqId("FAQ-002").question("Is shipping free?").build()));

		List<IngestedDocument> result = service.ingestFaqDocuments();

		assertThat(result).containsExactly(
				new IngestedDocument("id: FAQ-002\nquestion: Is shipping free?",
						Map.of("collectionName", "faq")));
		verify(faqRepository).findAll();
		verifyNoMoreInteractions(faqRepository, productRepository);
	}

	@Test
	@DisplayName("Reads a product record without a category and leaves the category key out of its metadata")
	void ingestProductDocuments_recordWithoutCategory_omitsCategoryFromMetadata() {
		MongoIngestionService service = new MongoIngestionService(faqRepository, productRepository);
		when(productRepository.findAll()).thenReturn(List.of(
				ProductEntity.builder().sku("TB-10").name("Systa Tab 10").priceUsd(329.0).build()));

		List<IngestedDocument> result = service.ingestProductDocuments();

		assertThat(result).containsExactly(
				new IngestedDocument("sku: TB-10\nname: Systa Tab 10\nprice_usd: 329.0",
						Map.of("collectionName", "products")));
		verify(productRepository).findAll();
		verifyNoMoreInteractions(faqRepository, productRepository);
	}

	@Test
	@DisplayName("Returns an empty list when the FAQ collection has no records")
	void ingestFaqDocuments_noRecords_returnsEmptyList() {
		MongoIngestionService service = new MongoIngestionService(faqRepository, productRepository);
		when(faqRepository.findAll()).thenReturn(List.of());

		List<IngestedDocument> result = service.ingestFaqDocuments();

		assertThat(result).isEmpty();
		verify(faqRepository).findAll();
		verifyNoMoreInteractions(faqRepository, productRepository);
	}
}
