package com.systa.product.ingest;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoMoreInteractions;
import static org.mockito.Mockito.when;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;

import com.systa.product.model.IngestedDocument;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.io.TempDir;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class IngestionServiceTest {

	private static final Path PROJECT_ROOT = Path.of(System.getProperty("user.dir"));
	private static final Path PDF_FOLDER = PROJECT_ROOT.resolve("data/pdf");
	private static final Path MARKDOWN_FOLDER = PROJECT_ROOT.resolve("data/markdown");

	@Mock
	private FileDocumentReader reader;

	private IngestionService service;

	@Test
	@DisplayName("Reads the PDF folder and returns its documents")
	void ingestPdfDocuments_readsPdfFolderAndReturnsItsDocuments() {
		service = new IngestionService(reader, "data/pdf", "data/markdown");
		List<IngestedDocument> readerResult = List.of(
				new IngestedDocument("Refunds are issued within 30 days\n", Map.of("fileName", "returns.pdf")));
		when(reader.readFolder(PDF_FOLDER)).thenReturn(readerResult);

		List<IngestedDocument> result = service.ingestPdfDocuments();

		assertThat(result).containsExactly(
				new IngestedDocument("Refunds are issued within 30 days\n", Map.of("fileName", "returns.pdf")));
		verify(reader).readFolder(PDF_FOLDER);
		verifyNoMoreInteractions(reader);
	}

	@Test
	@DisplayName("Reads the Markdown folder and returns its documents")
	void ingestMarkdownDocuments_readsMarkdownFolderAndReturnsItsDocuments() {
		service = new IngestionService(reader, "data/pdf", "data/markdown");
		List<IngestedDocument> readerResult = List.of(
				new IngestedDocument("# Shipping\n", Map.of("fileName", "shipping-policy.md")));
		when(reader.readFolder(MARKDOWN_FOLDER)).thenReturn(readerResult);

		List<IngestedDocument> result = service.ingestMarkdownDocuments();

		assertThat(result).containsExactly(
				new IngestedDocument("# Shipping\n", Map.of("fileName", "shipping-policy.md")));
		verify(reader).readFolder(MARKDOWN_FOLDER);
		verifyNoMoreInteractions(reader);
	}

	@Test
	@DisplayName("Propagates the exception when the reader fails")
	void ingestPdfDocuments_readerFails_exceptionPropagates() {
		Path missing = PROJECT_ROOT.resolve("missing/pdf");
		service = new IngestionService(reader, "missing/pdf", "data/markdown");
		when(reader.readFolder(missing))
				.thenThrow(new IllegalArgumentException("Not a directory: " + missing));

		assertThatThrownBy(service::ingestPdfDocuments)
				.isInstanceOf(IllegalArgumentException.class)
				.hasMessage("Not a directory: " + missing);
		verify(reader).readFolder(missing);
		verifyNoMoreInteractions(reader);
	}

	@Test
	@DisplayName("Rejects an absolute folder path outside the project root")
	void constructor_absolutePathOutsideProjectRoot_isRejected() {
		assertThatThrownBy(() -> new IngestionService(reader, "/", "data/markdown"))
				.isInstanceOf(IllegalArgumentException.class)
				.hasMessageContaining("ingest.pdf-folder must be a folder inside the project root");
		verifyNoMoreInteractions(reader);
	}

	@Test
	@DisplayName("Rejects a parent-directory traversal path")
	void constructor_parentTraversal_isRejected() {
		assertThatThrownBy(() -> new IngestionService(reader, "data/pdf", "../outside"))
				.isInstanceOf(IllegalArgumentException.class)
				.hasMessageContaining("ingest.markdown-folder must be a folder inside the project root");
		verifyNoMoreInteractions(reader);
	}

	@Test
	@DisplayName("Rejects the project root itself as a folder")
	void constructor_projectRootItself_isRejected() {
		assertThatThrownBy(() -> new IngestionService(reader, ".", "data/markdown"))
				.isInstanceOf(IllegalArgumentException.class)
				.hasMessageContaining("ingest.pdf-folder must be a folder inside the project root");
		verifyNoMoreInteractions(reader);
	}

	@Test
	@DisplayName("Rejects a folder that is a symlink to outside the project")
	void constructor_folderIsSymlinkToOutsideProject_isRejected(@TempDir Path outside) throws IOException {
		Path link = PROJECT_ROOT.resolve("target/ingest-symlink-test");
		Files.createDirectories(link.getParent());
		Files.deleteIfExists(link);
		Files.createSymbolicLink(link, outside);
		try {
			assertThatThrownBy(() -> new IngestionService(reader, "target/ingest-symlink-test", "data/markdown"))
					.isInstanceOf(IllegalArgumentException.class)
					.hasMessageContaining("ingest.pdf-folder must resolve to a folder inside the project root");
		} finally {
			Files.deleteIfExists(link);
		}
		verifyNoMoreInteractions(reader);
	}

	@Test
	@DisplayName("Rejects an empty folder setting")
	void constructor_emptyValue_isRejected() {
		assertThatThrownBy(() -> new IngestionService(reader, "", "data/markdown"))
				.isInstanceOf(IllegalArgumentException.class)
				.hasMessage("ingest.pdf-folder must not be blank");
		verifyNoMoreInteractions(reader);
	}

	@Test
	@DisplayName("Rejects a blank folder setting")
	void constructor_whitespaceValue_isRejected() {
		assertThatThrownBy(() -> new IngestionService(reader, "data/pdf", "   "))
				.isInstanceOf(IllegalArgumentException.class)
				.hasMessage("ingest.markdown-folder must not be blank");
		verifyNoMoreInteractions(reader);
	}
}
