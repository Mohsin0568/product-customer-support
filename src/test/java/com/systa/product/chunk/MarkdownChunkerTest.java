package com.systa.product.chunk;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.junit.jupiter.api.Assertions.assertTimeoutPreemptively;

import java.time.Duration;
import java.util.List;
import java.util.Map;

import com.systa.product.chunk.config.ChunkProperties;
import com.systa.product.model.IngestedChunk;
import com.systa.product.model.IngestedDocument;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class MarkdownChunkerTest {

	/** Builds a chunker with 4 characters per token, so a chunk of N tokens holds at most 4N characters. */
	private static MarkdownChunker chunker(final int maxTokens, final int overlapPercent) {
		final ChunkProperties properties = new ChunkProperties(maxTokens, overlapPercent, 4);
		return new MarkdownChunker(properties, new TokenEstimator(properties));
	}

	private static IngestedDocument markdown(final String fileName, final String content) {
		return new IngestedDocument(content, Map.of(IngestedDocument.METADATA_FILE_NAME, fileName));
	}

	@Test
	@DisplayName("Makes one chunk per heading section, with its heading path in metadata")
	void chunk_twoSections_oneChunkPerSection() {
		final IngestedDocument document = markdown("returns.md",
				"# Returns\n\nItems can be returned within 30 days.\n\n## Refunds\n\nRefunds go to the original card.");

		final List<IngestedChunk> result = chunker(400, 15).chunk(document);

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
		final IngestedDocument document = markdown("guide.md",
				"# Returns\n\nAlpha paragraph here.\n\nBeta paragraph here.\n\nGamma paragraph here.");

		final List<IngestedChunk> result = chunker(10, 0).chunk(document);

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
		final IngestedDocument document = markdown("notes.md",
				"aaaa bbbb\n\ncccc dddd\n\neeee ffff\n\ngggg hhhh");

		final List<IngestedChunk> result = chunker(10, 30).chunk(document);

		assertThat(result).containsExactly(
				new IngestedChunk("notes.md#0", "aaaa bbbb\n\ncccc dddd\n\neeee ffff",
						Map.of("fileName", "notes.md", "sourceType", "markdown", "chunkIndex", "0")),
				new IngestedChunk("notes.md#1", "eeee ffff\n\ngggg hhhh",
						Map.of("fileName", "notes.md", "sourceType", "markdown", "chunkIndex", "1")));
	}

	@Test
	@DisplayName("Does not treat a heading inside a fenced code block as a section boundary")
	void chunk_headingInsideFencedCode_isNotASection() {
		final IngestedDocument document = markdown("setup.md", "# Setup\n\n```\n# not a heading\n```");

		final List<IngestedChunk> result = chunker(400, 15).chunk(document);

		assertThat(result).containsExactly(
				new IngestedChunk("setup.md#0", "# Setup\n\n```\n# not a heading\n```",
						Map.of("fileName", "setup.md", "sourceType", "markdown", "chunkIndex", "0",
								"headingPath", "Setup")));
	}

	@Test
	@DisplayName("Keeps a tilde fence open until a closing tilde fence, ignoring backtick lines inside it")
	void chunk_tildeFenceWithBacktickLines_staysOpenUntilTildeClose() {
		final IngestedDocument document = markdown("tilde.md",
				"# A\n\n~~~\n# not heading\n```\n# still not\n~~~\n\n## B");

		final List<IngestedChunk> result = chunker(400, 15).chunk(document);

		assertThat(result).containsExactly(
				new IngestedChunk("tilde.md#0", "# A\n\n~~~\n# not heading\n```\n# still not\n~~~",
						Map.of("fileName", "tilde.md", "sourceType", "markdown", "chunkIndex", "0",
								"headingPath", "A")),
				new IngestedChunk("tilde.md#1", "## B",
						Map.of("fileName", "tilde.md", "sourceType", "markdown", "chunkIndex", "1",
								"headingPath", "A > B")));
	}

	@Test
	@DisplayName("Does not close a four-backtick fence on a shorter three-backtick line")
	void chunk_shorterClosingFence_doesNotCloseTheFence() {
		final IngestedDocument document = markdown("long-fence.md",
				"# A\n\n````\n```\n# inside\n```\n````\n\n## B");

		final List<IngestedChunk> result = chunker(400, 15).chunk(document);

		assertThat(result).containsExactly(
				new IngestedChunk("long-fence.md#0", "# A\n\n````\n```\n# inside\n```\n````",
						Map.of("fileName", "long-fence.md", "sourceType", "markdown", "chunkIndex", "0",
								"headingPath", "A")),
				new IngestedChunk("long-fence.md#1", "## B",
						Map.of("fileName", "long-fence.md", "sourceType", "markdown", "chunkIndex", "1",
								"headingPath", "A > B")));
	}

	@Test
	@DisplayName("Keeps text before the first heading as a chunk with no heading path")
	void chunk_textBeforeFirstHeading_hasNoHeadingPath() {
		final IngestedDocument document = markdown("intro.md", "Intro text.\n\n# Part\n\nBody text.");

		final List<IngestedChunk> result = chunker(400, 15).chunk(document);

		assertThat(result).containsExactly(
				new IngestedChunk("intro.md#0", "Intro text.",
						Map.of("fileName", "intro.md", "sourceType", "markdown", "chunkIndex", "0")),
				new IngestedChunk("intro.md#1", "# Part\n\nBody text.",
						Map.of("fileName", "intro.md", "sourceType", "markdown", "chunkIndex", "1",
								"headingPath", "Part")));
	}

	@Test
	@DisplayName("Cuts a paragraph with no whitespace in the window at the chunk limit")
	void chunk_paragraphWithoutSpaces_isCutAtTheLimit() {
		// 10 tokens = 40 characters per chunk.
		final IngestedDocument document = markdown("long.md", "x".repeat(50));

		final List<IngestedChunk> result = chunker(10, 0).chunk(document);

		assertThat(result).containsExactly(
				new IngestedChunk("long.md#0", "x".repeat(40),
						Map.of("fileName", "long.md", "sourceType", "markdown", "chunkIndex", "0")),
				new IngestedChunk("long.md#1", "x".repeat(10),
						Map.of("fileName", "long.md", "sourceType", "markdown", "chunkIndex", "1")));
	}

	@Test
	@DisplayName("Cuts a long paragraph at the last space before the limit, so no word is split")
	void chunk_longParagraphWithSpaces_isCutBetweenWords() {
		// 10 tokens = 40 characters per chunk. The first two 15-letter words fit with their space (31 characters).
		final String first = "A".repeat(15) + " " + "B".repeat(15);
		final String second = "C".repeat(15);
		final IngestedDocument document = markdown("words.md", first + " " + second);

		final List<IngestedChunk> result = chunker(10, 0).chunk(document);

		assertThat(result).containsExactly(
				new IngestedChunk("words.md#0", first,
						Map.of("fileName", "words.md", "sourceType", "markdown", "chunkIndex", "0")),
				new IngestedChunk("words.md#1", second,
						Map.of("fileName", "words.md", "sourceType", "markdown", "chunkIndex", "1")));
	}

	@Test
	@DisplayName("Truncates a long heading title and the heading path, ending them with an ellipsis")
	void chunk_longHeadingTitles_areTruncated() {
		final String longA = "a".repeat(300);
		final String longB = "b".repeat(300);
		final String longC = "c".repeat(300);
		final String titleA = "a".repeat(199) + "\u2026";
		final String titleB = "b".repeat(199) + "\u2026";
		final IngestedDocument document = markdown("wide.md",
				"# " + longA + "\n## " + longB + "\n### " + longC);

		final List<IngestedChunk> result = chunker(400, 15).chunk(document);

		// The third path would be 606 characters, so it is cut to 511 characters plus an ellipsis.
		final String pathThree = titleA + " > " + titleB + " > " + "c".repeat(105) + "\u2026";
		assertThat(result).containsExactly(
				new IngestedChunk("wide.md#0", "# " + longA,
						Map.of("fileName", "wide.md", "sourceType", "markdown", "chunkIndex", "0",
								"headingPath", titleA)),
				new IngestedChunk("wide.md#1", "## " + longB,
						Map.of("fileName", "wide.md", "sourceType", "markdown", "chunkIndex", "1",
								"headingPath", titleA + " > " + titleB)),
				new IngestedChunk("wide.md#2", "### " + longC,
						Map.of("fileName", "wide.md", "sourceType", "markdown", "chunkIndex", "2",
								"headingPath", pathThree)));
	}

	@Test
	@DisplayName("Finishes quickly on a heading line with a very long run of spaces")
	void chunk_headingWithLongSpaceRun_finishesQuickly() {
		// A heading longer than half a chunk with no body. Its title is capped, and its text is packed
		// like a paragraph: cut at the spaces, so the words "# a" and "b" become separate pieces.
		final String heading = "# a" + " ".repeat(100_000) + "b";
		final IngestedDocument document = markdown("long.md", heading);

		final List<IngestedChunk> result = assertTimeoutPreemptively(Duration.ofSeconds(5),
				() -> chunker(400, 15).chunk(document));

		assertThat(result).containsExactly(
				new IngestedChunk("long.md#0", "# a\n\nb",
						Map.of("fileName", "long.md", "sourceType", "markdown", "chunkIndex", "0",
								"headingPath", "a" + " ".repeat(198) + "\u2026")));
	}

	@Test
	@DisplayName("Keeps two paragraphs in one chunk when their text is exactly the token limit")
	void chunk_textExactlyAtTokenLimit_staysInOneChunk() {
		// 10 tokens = 40 characters. 20 + 2 separator + 18 = 40.
		final String content = "a".repeat(20) + "\n\n" + "b".repeat(18);
		final IngestedDocument document = markdown("edge.md", content);

		final List<IngestedChunk> result = chunker(10, 0).chunk(document);

		assertThat(result).containsExactly(
				new IngestedChunk("edge.md#0", content,
						Map.of("fileName", "edge.md", "sourceType", "markdown", "chunkIndex", "0")));
	}

	@Test
	@DisplayName("Splits two paragraphs when their text is one character over the token limit")
	void chunk_textOneCharacterOverTokenLimit_isSplit() {
		// 20 + 2 separator + 19 = 41, one character over 40.
		final IngestedDocument document = markdown("edge.md", "a".repeat(20) + "\n\n" + "b".repeat(19));

		final List<IngestedChunk> result = chunker(10, 0).chunk(document);

		assertThat(result).containsExactly(
				new IngestedChunk("edge.md#0", "a".repeat(20),
						Map.of("fileName", "edge.md", "sourceType", "markdown", "chunkIndex", "0")),
				new IngestedChunk("edge.md#1", "b".repeat(19),
						Map.of("fileName", "edge.md", "sourceType", "markdown", "chunkIndex", "1")));
	}

	@Test
	@DisplayName("Returns no chunks for a document with only whitespace")
	void chunk_blankContent_returnsNoChunks() {
		final List<IngestedChunk> result = chunker(400, 15).chunk(markdown("blank.md", "  \n\n  \n"));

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
