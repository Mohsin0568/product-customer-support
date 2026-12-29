package com.systa.product.chunk;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import com.systa.product.chunk.config.ChunkProperties;
import com.systa.product.model.IngestedChunk;
import com.systa.product.model.IngestedDocument;
import org.springframework.stereotype.Component;

/**
 * Splits a Markdown document into chunks of at most {@code ingest.chunk.max-tokens}.
 * <ul>
 *   <li>The document is first divided into sections at its headings. Headings inside fenced code
 *       blocks do not start a section.</li>
 *   <li>Each section is packed into chunks along paragraph boundaries. A paragraph longer than a
 *       chunk is cut at the last space before the limit, or at the limit when there is no space.</li>
 *   <li>Each chunk starts with its section's heading line, so it keeps its context when it is
 *       retrieved alone. The heading path (such as "Returns > Refunds") goes in metadata. Titles are
 *       capped at 200 characters and the full path at 512 characters, ending with an ellipsis.</li>
 *   <li>Neighbouring chunks of the same section share the trailing paragraphs of the previous chunk,
 *       up to {@code ingest.chunk.overlap-percent} of the chunk size.</li>
 * </ul>
 * Chunk ids are the file name and the chunk index, such as {@code faq.md#0}.
 */
@Component
public class MarkdownChunker {

	/** Value of {@link IngestedChunk#METADATA_SOURCE_TYPE} for chunks made by this class. */
	static final String SOURCE_TYPE = "markdown";

	/** Longest heading title kept in metadata, in characters. */
	static final int TITLE_MAX_CHARS = 200;

	/** Longest heading path kept in metadata, in characters. */
	static final int HEADING_PATH_MAX_CHARS = 512;

	private static final String ELLIPSIS = "\u2026";
	private static final Pattern HEADING = Pattern.compile("^(#{1,6})\\s+(\\S.*)?$");
	private static final Pattern FENCE_LINE = Pattern.compile("^\\s*(`{3,}|~{3,})(.*)$");
	private static final Pattern PARAGRAPH_BREAK = Pattern.compile("\\n\\s*\\n");
	private static final String PARAGRAPH_SEPARATOR = "\n\n";
	private static final int SEPARATOR_CHARS = PARAGRAPH_SEPARATOR.length();
	private static final String HEADING_PATH_SEPARATOR = " > ";

	private final int maxTokens;
	/**
	 * The token limit in characters. The estimator rounds up, so a text of at most this many characters is
	 * at most {@code maxTokens} tokens. Packing uses characters, and the estimator checks each finished chunk.
	 */
	private final int maxChars;
	/** The overlap limit in characters, under the same rule as {@link #maxChars}. */
	private final int overlapChars;
	private final TokenEstimator tokens;

	public MarkdownChunker(final ChunkProperties properties, final TokenEstimator tokens) {
		this.maxTokens = properties.maxTokens();
		this.maxChars = properties.maxTokens() * properties.charsPerToken();
		final int overlapTokens = (int) ((long) properties.maxTokens() * properties.overlapPercent() / 100);
		this.overlapChars = overlapTokens * properties.charsPerToken();
		this.tokens = tokens;
	}

	/**
	 * Splits a Markdown document into chunks.
	 *
	 * @param document a document read from a Markdown file, with its file name in metadata
	 * @return the chunks in document order; empty if the document has no text
	 * @throws NullPointerException if the document is null or has no file name
	 */
	public List<IngestedChunk> chunk(final IngestedDocument document) {
		Objects.requireNonNull(document, "document must not be null");
		final String fileName = document.metadata().get(IngestedDocument.METADATA_FILE_NAME);
		Objects.requireNonNull(fileName, "document must have a file name");

		final List<IngestedChunk> chunks = new ArrayList<>();
		for (final Section section : parseSections(document.content())) {
			for (final String text : packSection(section.headingLine(), section.body())) {
				chunks.add(toChunk(fileName, chunks.size(), section.headingPath(), text));
			}
		}
		return chunks;
	}

	private static IngestedChunk toChunk(final String fileName, final int index, final String headingPath,
										 final String text) {
		final Map<String, String> metadata = new HashMap<>();
		metadata.put(IngestedDocument.METADATA_FILE_NAME, fileName);
		metadata.put(IngestedChunk.METADATA_SOURCE_TYPE, SOURCE_TYPE);
		metadata.put(IngestedChunk.METADATA_CHUNK_INDEX, String.valueOf(index));
		if (!headingPath.isEmpty()) {
			metadata.put(IngestedChunk.METADATA_HEADING_PATH, headingPath);
		}
		return new IngestedChunk(fileName + "#" + index, text, metadata);
	}

	/** A part of the document under one heading. The heading line is null before the first heading. */
	private record Section(String headingLine, String headingPath, String body) {
	}

	private static List<Section> parseSections(final String content) {
		final List<Section> sections = new ArrayList<>();
		final String[] titles = new String[7];
		String headingLine = null;
		String headingPath = "";
		List<String> bodyLines = new ArrayList<>();
		String openFence = null;

		for (final String line : content.split("\\R", -1)) {
			final Matcher fence = FENCE_LINE.matcher(line);
			if (openFence != null) {
				// Inside a fence, only a closing line of the same marker character and at least the same
				// length ends it. Every line in the fence is body text, even if it looks like a heading.
				if (fence.matches() && fence.group(2).isBlank() && closes(fence.group(1), openFence)) {
					openFence = null;
				}
				bodyLines.add(line);
				continue;
			}
			if (fence.matches()) {
				openFence = fence.group(1);
				bodyLines.add(line);
				continue;
			}
			final Matcher heading = HEADING.matcher(line);
			if (heading.matches()) {
				addSection(sections, headingLine, headingPath, bodyLines);
				final int level = heading.group(1).length();
				titles[level] = truncate(titleOf(heading.group(2)), TITLE_MAX_CHARS);
				for (int deeper = level + 1; deeper < titles.length; deeper++) {
					titles[deeper] = null;
				}
				headingLine = line.strip();
				headingPath = truncate(joinHeadingPath(titles), HEADING_PATH_MAX_CHARS);
				bodyLines = new ArrayList<>();
			} else {
				bodyLines.add(line);
			}
		}
		addSection(sections, headingLine, headingPath, bodyLines);
		return sections;
	}

	private static boolean closes(final String marker, final String open) {
		return marker.charAt(0) == open.charAt(0) && marker.length() >= open.length();
	}

	private static String titleOf(final String captured) {
		return captured == null ? "" : captured.strip();
	}

	private static void addSection(final List<Section> sections, final String headingLine, final String headingPath,
								   final List<String> bodyLines) {
		final String body = String.join("\n", bodyLines).strip();
		if (headingLine != null || !body.isEmpty()) {
			sections.add(new Section(headingLine, headingPath, body));
		}
	}

	private static String joinHeadingPath(final String[] titles) {
		final List<String> present = new ArrayList<>();
		for (final String title : titles) {
			if (title != null) {
				present.add(title);
			}
		}
		return String.join(HEADING_PATH_SEPARATOR, present);
	}

	/** Shortens a value to a maximum length, ending a shortened value with an ellipsis. */
	private static String truncate(final String value, final int maxChars) {
		return value.length() <= maxChars ? value : value.substring(0, maxChars - 1) + ELLIPSIS;
	}

	/**
	 * Packs one section into chunk texts. The heading line is used as the prefix of every chunk. It
	 * is left out when it would take more than half of a chunk, so that the body still has room.
	 */
	private List<String> packSection(final String headingLine, final String body) {
		String prefix = headingLine == null ? "" : headingLine;
		if (overhead(prefix) > maxChars / 2) {
			prefix = "";
		}
		final List<String> paragraphs = new ArrayList<>();
		for (final String paragraph : PARAGRAPH_BREAK.split(body)) {
			if (!paragraph.isBlank()) {
				paragraphs.addAll(fitParagraph(prefix, paragraph));
			}
		}
		if (paragraphs.isEmpty()) {
			if (headingLine == null) {
				return List.of();
			}
			// A heading too long to be a prefix is itself text, so it is packed like a paragraph.
			return prefix.isEmpty() ? pack("", fitParagraph("", headingLine)) : List.of(prefix);
		}
		return pack(prefix, paragraphs);
	}

	/**
	 * Cuts a paragraph that is too long for a chunk into pieces that fit. Each cut is made at the last
	 * whitespace before the limit, so words stay whole. A cut is made at the limit only when the window
	 * has no whitespace at all.
	 */
	private List<String> fitParagraph(final String prefix, final String paragraph) {
		if (fits(prefix, List.of(paragraph))) {
			return List.of(paragraph);
		}
		final int room = maxChars - overhead(prefix);
		final List<String> pieces = new ArrayList<>();
		int start = 0;
		while (start < paragraph.length()) {
			int end = Math.min(paragraph.length(), start + room);
			if (end < paragraph.length() && !Character.isWhitespace(paragraph.charAt(end))) {
				final int space = lastWhitespace(paragraph, start, end);
				if (space > start) {
					end = space;
				}
			}
			final String piece = paragraph.substring(start, end).strip();
			if (!piece.isEmpty()) {
				pieces.add(piece);
			}
			start = end;
			while (start < paragraph.length() && Character.isWhitespace(paragraph.charAt(start))) {
				start++;
			}
		}
		return pieces;
	}

	/** The index of the last whitespace character in (from, to), or -1 when there is none. */
	private static int lastWhitespace(final String text, final int from, final int to) {
		for (int i = to - 1; i > from; i--) {
			if (Character.isWhitespace(text.charAt(i))) {
				return i;
			}
		}
		return -1;
	}

	/**
	 * Groups paragraphs into chunks. The running length of the current chunk is kept as the paragraphs are
	 * added, so each paragraph is checked in constant time rather than re-rendering the whole chunk.
	 */
	private List<String> pack(final String prefix, final List<String> paragraphs) {
		final int prefixChars = overhead(prefix);
		final List<String> texts = new ArrayList<>();
		List<String> current = new ArrayList<>();
		int currentChars = 0;
		for (final String paragraph : paragraphs) {
			if (!current.isEmpty() && prefixChars + currentChars + SEPARATOR_CHARS + paragraph.length() > maxChars) {
				texts.add(finished(prefix, current));
				current = overlapTail(prefixChars, current, paragraph);
				currentChars = joinedLength(current);
			}
			currentChars = current.isEmpty() ? paragraph.length() : currentChars + SEPARATOR_CHARS + paragraph.length();
			current.add(paragraph);
		}
		if (!current.isEmpty()) {
			texts.add(finished(prefix, current));
		}
		return texts;
	}

	/**
	 * The trailing paragraphs of a full chunk that the next chunk repeats. They must fit within the
	 * overlap budget, and together with the next paragraph they must still fit in one chunk.
	 */
	private List<String> overlapTail(final int prefixChars, final List<String> current, final String next) {
		final List<String> tail = new ArrayList<>();
		int tailChars = 0;
		for (int i = current.size() - 1; i >= 0; i--) {
			final String paragraph = current.get(i);
			final int candidateChars = tail.isEmpty()
					? paragraph.length()
					: paragraph.length() + SEPARATOR_CHARS + tailChars;
			if (candidateChars > overlapChars
					|| prefixChars + candidateChars + SEPARATOR_CHARS + next.length() > maxChars) {
				break;
			}
			tail.add(paragraph);
			tailChars = candidateChars;
		}
		Collections.reverse(tail);
		return tail;
	}

	/** Renders a finished chunk and checks it against the token limit with the estimator. */
	private String finished(final String prefix, final List<String> paragraphs) {
		final String text = render(prefix, paragraphs);
		if (tokens.countTokens(text) > maxTokens) {
			throw new IllegalStateException("chunk exceeds " + maxTokens + " tokens: " + text.length() + " characters");
		}
		return text;
	}

	private boolean fits(final String prefix, final List<String> paragraphs) {
		return tokens.countTokens(render(prefix, paragraphs)) <= maxTokens;
	}

	private static int joinedLength(final List<String> paragraphs) {
		int length = 0;
		for (final String paragraph : paragraphs) {
			length = length == 0 ? paragraph.length() : length + SEPARATOR_CHARS + paragraph.length();
		}
		return length;
	}

	private static String render(final String prefix, final List<String> paragraphs) {
		final String body = String.join(PARAGRAPH_SEPARATOR, paragraphs);
		return prefix.isEmpty() ? body : prefix + PARAGRAPH_SEPARATOR + body;
	}

	private static int overhead(final String prefix) {
		return prefix.isEmpty() ? 0 : prefix.length() + SEPARATOR_CHARS;
	}
}
