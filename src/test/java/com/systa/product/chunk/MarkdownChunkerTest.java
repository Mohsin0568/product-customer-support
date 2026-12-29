package com.systa.product.chunk;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.List;
import java.util.Map;

import com.systa.product.chunk.config.ChunkProperties;
import com.systa.product.model.IngestedChunk;
import com.systa.product.model.IngestedDocument;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class MarkdownChunkerTest {

	/** Builds a chunker with 4 characters per token, so a chunk of N tokens holds at most 4N characters. */
	private static MarkdownChunker chunker(int maxTokens, int overlapPercent) {
		ChunkProperties properties = new ChunkProperties(maxTokens, overlapPercent, 4);
		return new MarkdownChunker(properties, new TokenEstimator(properties));
	}

	private static IngestedDocument markdown(String fileName, String content) {
		return new IngestedDocument(content, Map.of(IngestedDocument.METADATA_FILE_NAME, fileName));
	}

	@Test
	@DisplayName("Makes one chunk per heading section, with its heading path in metadata")
	void chunk_twoSections_oneChunkPerSection() {
		IngestedDocument document = markdown("returns.md",
				"# Returns\n\nItems can be returned within 30 days.\n\n## Refunds\n\nRefunds go to the original card.");

		List<IngestedChunk> result = chunker(400, 15).chunk(document);

		assertThat(result).containsExactly(
				new IngestedChunk("returns.md#0", "# Returns\n\nItems can be returned within 30 days.",
						Map.of("fileName", "returns.md", "sourceType", "markdown", "chunkIndex", "0",
								"headingPath", "Returns")),
				new IngestedChunk("returns.md#1", "## Refunds\n\nRefunds go to the original card.",
						Map.of("fileName", "returns.md", "sourceType", "markdown", "chunkIndex", "1",
								"headingPath", "Returns > Refunds")));
	}

	@Test
	@DisplayName("Splits a long section between paragraphs and repeats its heading line in every chunk")
	void chunk_longSection_splitsBetweenParagraphs() {
		IngestedDocument document = markdown("guide.md",
				"# Returns\n\nAlpha paragraph here.\n\nBeta paragraph here.\n\nGamma paragraph here.");

		List<IngestedChunk> result = chunker(10, 0).chunk(document);

		assertThat(result).containsExactly(
				new IngestedChunk("guide.md#0", "# Returns\n\nAlpha paragraph here.",
						Map.of("fileName", "guide.md", "sourceType", "markdown", "chunkIndex", "0",
								"headingPath", "Returns")),
				new IngestedChunk("guide.md#1", "# Returns\n\nBeta paragraph here.",
						Map.of("fileName", "guide.md", "sourceType", "markdown", "chunkIndex", "1",
								"headingPath", "Returns")),
				new IngestedChunk("guide.md#2", "# Returns\n\nGamma paragraph here.",
						Map.of("fileName", "guide.md", "sourceType", "markdown", "chunkIndex", "2",
								"headingPath", "Returns")));
	}

	@Test
	@DisplayName("Repeats the trailing paragraph of a full chunk in the next one, within the overlap budget")
	void chunk_withOverlap_repeatsTrailingParagraph() {
		// 10 tokens = 40 characters per chunk; 30% overlap = 3 tokens. Three paragraphs fill the first chunk.
		IngestedDocument document = markdown("notes.md",
				"aaaa bbbb\n\ncccc dddd\n\neeee ffff\n\ngggg hhhh");

		List<IngestedChunk> result = chunker(10, 30).chunk(document);

		assertThat(result).containsExactly(
				new IngestedChunk("notes.md#0", "aaaa bbbb\n\ncccc dddd\n\neeee ffff",
						Map.of("fileName", "notes.md", "sourceType", "markdown", "chunkIndex", "0")),
				new IngestedChunk("notes.md#1", "eeee ffff\n\ngggg hhhh",
						Map.of("fileName", "notes.md", "sourceType", "markdown", "chunkIndex", "1")));
	}

	@Test
	@DisplayName("Does not treat a heading inside a fenced code block as a section boundary")
	void chunk_headingInsideFencedCode_isNotASection() {
		IngestedDocument document = markdown("setup.md", "# Setup\n\n```\n# not a heading\n```");

		List<IngestedChunk> result = chunker(400, 15).chunk(document);

		assertThat(result).containsExactly(
				new IngestedChunk("setup.md#0", "# Setup\n\n```\n# not a heading\n```",
						Map.of("fileName", "setup.md", "sourceType", "markdown", "chunkIndex", "0",
								"headingPath", "Setup")));
	}

	@Test
	@DisplayName("Keeps text before the first heading as a chunk with no heading path")
	void chunk_textBeforeFirstHeading_hasNoHeadingPath() {
		IngestedDocument document = markdown("intro.md", "Intro text.\n\n# Part\n\nBody text.");

		List<IngestedChunk> result = chunker(400, 15).chunk(document);

		assertThat(result).containsExactly(
				new IngestedChunk("intro.md#0", "Intro text.",
						Map.of("fileName", "intro.md", "sourceType", "markdown", "chunkIndex", "0")),
				new IngestedChunk("intro.md#1", "# Part\n\nBody text.",
						Map.of("fileName", "intro.md", "sourceType", "markdown", "chunkIndex", "1",
								"headingPath", "Part")));
	}

	@Test
	@DisplayName("Cuts a paragraph longer than a chunk into pieces by characters")
	void chunk_paragraphLongerThanChunk_isCutIntoPieces() {
		// 10 tokens = 40 characters per chunk.
		IngestedDocument document = markdown("long.md", "x".repeat(50));

		List<IngestedChunk> result = chunker(10, 0).chunk(document);

		assertThat(result).containsExactly(
				new IngestedChunk("long.md#0", "x".repeat(40),
						Map.of("fileName", "long.md", "sourceType", "markdown", "chunkIndex", "0")),
				new IngestedChunk("long.md#1", "x".repeat(10),
						Map.of("fileName", "long.md", "sourceType", "markdown", "chunkIndex", "1")));
	}

	@Test
	@DisplayName("Returns no chunks for a document with only whitespace")
	void chunk_blankContent_returnsNoChunks() {
		List<IngestedChunk> result = chunker(400, 15).chunk(markdown("blank.md", "  \n\n  \n"));

		assertThat(result).isEmpty();
	}

	@Test
	@DisplayName("Rejects a null document")
	void chunk_nullDocument_isRejected() {
		assertThatThrownBy(() -> chunker(400, 15).chunk(null))
				.isInstanceOf(NullPointerException.class)
				.hasMessage("document must not be null");
	}

	@Test
	@DisplayName("Rejects a document without a file name, because chunk ids are built from it")
	void chunk_documentWithoutFileName_isRejected() {
		assertThatThrownBy(() -> chunker(400, 15).chunk(new IngestedDocument("# Title\n\nText.", Map.of())))
				.isInstanceOf(NullPointerException.class)
				.hasMessage("document must have a file name");
	}
}
