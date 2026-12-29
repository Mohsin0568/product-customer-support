package com.systa.product.chunk;

import static org.assertj.core.api.Assertions.assertThat;

import java.net.URISyntaxException;
import java.net.URL;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import java.util.Objects;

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

	private final ApplicationContextRunner runner = new ApplicationContextRunner()
			.withUserConfiguration(ChunkingConfiguration.class, TokenEstimator.class, MarkdownChunker.class,
					FileDocumentReader.class);

	/**
	 * The fixture folder on the test classpath. Resolving it this way works from any working directory.
	 */
	private static Path markdownFixtures() {
		final URL resource = MarkdownChunkerIntegrationTest.class.getClassLoader()
				.getResource("ingest-data/markdown");
		Objects.requireNonNull(resource, "ingest-data/markdown must be on the test classpath");
		try {
			return Path.of(resource.toURI());
		} catch (final URISyntaxException e) {
			throw new IllegalStateException("Markdown fixture folder has an invalid URI: " + resource, e);
		}
	}

	@Test
	@DisplayName("Chunks the Markdown fixture into one chunk and ignores the unsupported file beside it")
	void chunk_markdownFixtureFolder_returnsOneChunkForTheFaqFile() {
		runner.run(context -> {
			final List<IngestedDocument> documents = context.getBean(FileDocumentReader.class)
					.readFolder(markdownFixtures());

			final List<IngestedChunk> result = documents.stream()
					.flatMap(document -> context.getBean(MarkdownChunker.class).chunk(document).stream())
					.toList();

			assertThat(result).containsExactly(
					new IngestedChunk("faq.md#0", "# FAQ\n\nHow do I reset my password?",
							Map.of("fileName", "faq.md", "sourceType", "markdown", "chunkIndex", "0",
									"headingPath", "FAQ")));
		});
	}
}
