package com.systa.product.chunk;

import static org.assertj.core.api.Assertions.assertThat;

import java.nio.file.Path;
import java.util.List;
import java.util.Map;

import com.systa.product.chunk.config.ChunkingConfiguration;
import com.systa.product.ingest.FileDocumentReader;
import com.systa.product.model.IngestedChunk;
import com.systa.product.model.IngestedDocument;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;

/**
 * Reads the committed Markdown fixtures with the real {@link FileDocumentReader} and chunks them with
 * the chunker wired through Spring, using the default chunk settings.
 */
class MarkdownChunkerIntegrationTest {

	private static final Path MARKDOWN_FIXTURES = Path.of("src/test/resources/ingest-data/markdown");

	private final ApplicationContextRunner runner = new ApplicationContextRunner()
			.withUserConfiguration(ChunkingConfiguration.class, TokenEstimator.class, MarkdownChunker.class,
					FileDocumentReader.class);

	@Test
	@DisplayName("Chunks the Markdown fixture into one chunk and ignores the unsupported file beside it")
	void chunk_markdownFixtureFolder_returnsOneChunkForTheFaqFile() {
		runner.run(context -> {
			List<IngestedDocument> documents = context.getBean(FileDocumentReader.class)
					.readFolder(MARKDOWN_FIXTURES);

			List<IngestedChunk> result = documents.stream()
					.flatMap(document -> context.getBean(MarkdownChunker.class).chunk(document).stream())
					.toList();

			assertThat(result).containsExactly(
					new IngestedChunk("faq.md#0", "# FAQ\n\nHow do I reset my password?",
							Map.of("fileName", "faq.md", "sourceType", "markdown", "chunkIndex", "0",
									"headingPath", "FAQ")));
		});
	}
}
