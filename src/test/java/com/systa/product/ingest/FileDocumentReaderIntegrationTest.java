package com.systa.product.ingest;

import static org.assertj.core.api.Assertions.assertThat;

import java.net.URISyntaxException;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;

import com.systa.product.model.IngestedDocument;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/**
 * Reads a real folder of committed PDF and Markdown fixtures from the classpath.
 * Step 1 touches no database or vector store, so the filesystem is the only collaborator.
 */
class FileDocumentReaderIntegrationTest {

	private final FileDocumentReader reader = new FileDocumentReader();

	@Test
	@DisplayName("Reads every supported fixture file with its content and file name")
	void readFolder_fixtureFolder_returnsEverySupportedFileWithContentAndFileName() throws URISyntaxException {
		Path dataFolder = Path.of(getClass().getResource("/ingest-data").toURI());

		List<IngestedDocument> result = reader.readFolder(dataFolder);

		assertThat(result).containsExactly(
				new IngestedDocument("# FAQ\n\nHow do I reset my password?\n", Map.of("fileName", "faq.md")),
				new IngestedDocument("Return policy: items can be returned within 30 days.\n",
						Map.of("fileName", "returns-policy.pdf")));
	}
}
