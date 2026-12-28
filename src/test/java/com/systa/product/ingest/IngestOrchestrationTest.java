package com.systa.product.ingest;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoMoreInteractions;
import static org.mockito.Mockito.when;

import java.util.List;
import java.util.Map;

import com.systa.product.model.IngestedDocument;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class IngestOrchestrationTest {

	@Mock
	private IngestionService ingestionService;

	@Mock
	private MongoIngestionService mongoIngestionService;

	@Test
	@DisplayName("Builds documents from every source in PDF, Markdown, FAQ, products order")
	void ingest_allSources_returnsDocumentsInSourceOrder() {
		IngestOrchestration orchestration = new IngestOrchestration(ingestionService, mongoIngestionService);
		IngestedDocument pdf = new IngestedDocument("pdf text\n", Map.of("fileName", "returns-policy.pdf"));
		IngestedDocument markdown = new IngestedDocument("# FAQ\n", Map.of("fileName", "faq.md"));
		IngestedDocument faq = new IngestedDocument("id: FAQ-001",
				Map.of("collectionName", "faq"));
		IngestedDocument product = new IngestedDocument("sku: TB-10",
				Map.of("collectionName", "products"));
		when(ingestionService.ingestPdfDocuments()).thenReturn(List.of(pdf));
		when(ingestionService.ingestMarkdownDocuments()).thenReturn(List.of(markdown));
		when(mongoIngestionService.ingestFaqDocuments()).thenReturn(List.of(faq));
		when(mongoIngestionService.ingestProductDocuments()).thenReturn(List.of(product));

		List<IngestedDocument> result = orchestration.ingest();

		assertThat(result).containsExactly(pdf, markdown, faq, product);
		verify(ingestionService).ingestPdfDocuments();
		verify(ingestionService).ingestMarkdownDocuments();
		verify(mongoIngestionService).ingestFaqDocuments();
		verify(mongoIngestionService).ingestProductDocuments();
		verifyNoMoreInteractions(ingestionService, mongoIngestionService);
	}

	@Test
	@DisplayName("Builds the one named PDF file and touches no other source")
	void ingest_pdfSource_readsOnlyThatFile() {
		IngestOrchestration orchestration = new IngestOrchestration(ingestionService, mongoIngestionService);
		IngestedDocument pdf = new IngestedDocument("pdf text\n", Map.of("fileName", "returns-policy.pdf"));
		when(ingestionService.ingestPdfFile("returns-policy.pdf")).thenReturn(List.of(pdf));

		List<IngestedDocument> result = orchestration.ingest(IngestSource.PDF, "returns-policy.pdf");

		assertThat(result).containsExactly(pdf);
		verify(ingestionService).ingestPdfFile("returns-policy.pdf");
		verify(ingestionService, never()).ingestPdfDocuments();
		verify(ingestionService, never()).ingestMarkdownDocuments();
		verify(ingestionService, never()).ingestMarkdownFile(any());
		verify(mongoIngestionService, never()).ingestFaqDocuments();
		verify(mongoIngestionService, never()).ingestProductDocuments();
		verifyNoMoreInteractions(ingestionService, mongoIngestionService);
	}

	@Test
	@DisplayName("Builds the one named Markdown file and touches no other source")
	void ingest_markdownSource_readsOnlyThatFile() {
		IngestOrchestration orchestration = new IngestOrchestration(ingestionService, mongoIngestionService);
		IngestedDocument markdown = new IngestedDocument("# FAQ\n", Map.of("fileName", "faq.md"));
		when(ingestionService.ingestMarkdownFile("faq.md")).thenReturn(List.of(markdown));

		List<IngestedDocument> result = orchestration.ingest(IngestSource.MARKDOWN, "faq.md");

		assertThat(result).containsExactly(markdown);
		verify(ingestionService).ingestMarkdownFile("faq.md");
		verify(ingestionService, never()).ingestPdfDocuments();
		verify(ingestionService, never()).ingestMarkdownDocuments();
		verify(ingestionService, never()).ingestPdfFile(any());
		verify(mongoIngestionService, never()).ingestFaqDocuments();
		verify(mongoIngestionService, never()).ingestProductDocuments();
		verifyNoMoreInteractions(ingestionService, mongoIngestionService);
	}

	@Test
	@DisplayName("Builds the FAQ collection when the name is the FAQ collection name")
	void ingest_faqSourceWithCollectionName_readsFaqCollectionOnly() {
		IngestOrchestration orchestration = new IngestOrchestration(ingestionService, mongoIngestionService);
		IngestedDocument faq = new IngestedDocument("id: FAQ-001", Map.of("collectionName", "faq"));
		when(mongoIngestionService.ingestFaqDocuments()).thenReturn(List.of(faq));

		List<IngestedDocument> result = orchestration.ingest(IngestSource.FAQ, "faq");

		assertThat(result).containsExactly(faq);
		verify(mongoIngestionService).ingestFaqDocuments();
		verify(mongoIngestionService, never()).ingestProductDocuments();
		verify(ingestionService, never()).ingestPdfDocuments();
		verify(ingestionService, never()).ingestMarkdownDocuments();
		verify(ingestionService, never()).ingestPdfFile(any());
		verify(ingestionService, never()).ingestMarkdownFile(any());
		verifyNoMoreInteractions(ingestionService, mongoIngestionService);
	}

	@Test
	@DisplayName("Builds the products collection when the name is the products collection name")
	void ingest_productsSourceWithCollectionName_readsProductsCollectionOnly() {
		IngestOrchestration orchestration = new IngestOrchestration(ingestionService, mongoIngestionService);
		IngestedDocument product = new IngestedDocument("sku: TB-10", Map.of("collectionName", "products"));
		when(mongoIngestionService.ingestProductDocuments()).thenReturn(List.of(product));

		List<IngestedDocument> result = orchestration.ingest(IngestSource.PRODUCTS, "products");

		assertThat(result).containsExactly(product);
		verify(mongoIngestionService).ingestProductDocuments();
		verify(mongoIngestionService, never()).ingestFaqDocuments();
		verify(ingestionService, never()).ingestPdfDocuments();
		verify(ingestionService, never()).ingestMarkdownDocuments();
		verify(ingestionService, never()).ingestPdfFile(any());
		verify(ingestionService, never()).ingestMarkdownFile(any());
		verifyNoMoreInteractions(ingestionService, mongoIngestionService);
	}

	@Test
	@DisplayName("Rejects a collection name that does not match the source, without reading anything")
	void ingest_faqSourceWithProductsName_isRejectedBeforeReading() {
		IngestOrchestration orchestration = new IngestOrchestration(ingestionService, mongoIngestionService);

		assertThatThrownBy(() -> orchestration.ingest(IngestSource.FAQ, "products"))
				.isInstanceOf(IllegalArgumentException.class)
				.hasMessage("Unknown collection for FAQ: products, expected faq");
		verifyNoMoreInteractions(ingestionService, mongoIngestionService);
	}
}
