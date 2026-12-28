package com.systa.product.ingest;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.List;
import java.util.Map;

import com.systa.product.model.IngestedDocument;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/**
 * Runs the service against real PDF and Markdown fixture folders with the real {@link FileDocumentReader}.
 * Step 1 touches no database or vector store, so the filesystem is the only collaborator.
 */
class IngestionServiceIntegrationTest {

	private static final String PDF_FIXTURES = "src/test/resources/ingest-data/pdf";
	private static final String MARKDOWN_FIXTURES = "src/test/resources/ingest-data/markdown";

	@Test
	@DisplayName("Returns only the PDF file from the fixture PDF folder")
	void ingestPdfDocuments_fixturePdfFolder_returnsOnlyThePdfFile() {
		IngestionService service = new IngestionService(new FileDocumentReader(), PDF_FIXTURES, MARKDOWN_FIXTURES);

		List<IngestedDocument> result = service.ingestPdfDocuments();

		assertThat(result).containsExactly(
				new IngestedDocument("Return policy: items can be returned within 30 days.\n",
						Map.of("fileName", "returns-policy.pdf")));
	}

	@Test
	@DisplayName("Returns only Markdown files and ignores other files in the fixture Markdown folder")
	void ingestMarkdownDocuments_fixtureMarkdownFolder_returnsOnlyMarkdownAndIgnoresOtherFiles() {
		IngestionService service = new IngestionService(new FileDocumentReader(), PDF_FIXTURES, MARKDOWN_FIXTURES);

		List<IngestedDocument> result = service.ingestMarkdownDocuments();

		assertThat(result).containsExactly(
				new IngestedDocument("# FAQ\n\nHow do I reset my password?\n", Map.of("fileName", "faq.md")));
	}

	@Test
	@DisplayName("Reads one named PDF file from the fixture PDF folder")
	void ingestPdfFile_fixtureFileName_returnsThatFileOnly() {
		IngestionService service = new IngestionService(new FileDocumentReader(), PDF_FIXTURES, MARKDOWN_FIXTURES);

		List<IngestedDocument> result = service.ingestPdfFile("returns-policy.pdf");

		assertThat(result).containsExactly(
				new IngestedDocument("Return policy: items can be returned within 30 days.\n",
						Map.of("fileName", "returns-policy.pdf")));
	}

	@Test
	@DisplayName("Reads one named Markdown file from the fixture Markdown folder")
	void ingestMarkdownFile_fixtureFileName_returnsThatFileOnly() {
		IngestionService service = new IngestionService(new FileDocumentReader(), PDF_FIXTURES, MARKDOWN_FIXTURES);

		List<IngestedDocument> result = service.ingestMarkdownFile("faq.md");

		assertThat(result).containsExactly(
				new IngestedDocument("# FAQ\n\nHow do I reset my password?\n", Map.of("fileName", "faq.md")));
	}

	@Test
	@DisplayName("Rejects a named PDF file that is not in the fixture PDF folder")
	void ingestPdfFile_missingFileName_isRejected() {
		IngestionService service = new IngestionService(new FileDocumentReader(), PDF_FIXTURES, MARKDOWN_FIXTURES);

		assertThatThrownBy(() -> service.ingestPdfFile("missing.pdf"))
				.isInstanceOf(IllegalArgumentException.class)
				.hasMessageStartingWith("Not a regular file (missing, or a symbolic link): ");
	}
}
