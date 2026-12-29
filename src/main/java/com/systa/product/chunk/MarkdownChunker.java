package com.systa.product.chunk;

import java.util.ArrayList;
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
 *       chunk is cut into pieces by characters.</li>
 *   <li>Each chunk starts with its section's heading line, so it keeps its context when it is
 *       retrieved alone. The heading path (such as "Returns > Refunds") goes in metadata.</li>
 *   <li>Neighbouring chunks of the same section share the trailing paragraphs of the previous chunk,
 *       up to {@code ingest.chunk.overlap-percent} of the chunk size.</li>
 * </ul>
 * Chunk ids are the file name and the chunk index, such as {@code faq.md#0}.
 */
@Component
public class MarkdownChunker {

	/** Value of {@link IngestedChunk#METADATA_SOURCE_TYPE} for chunks made by this class. */
	static final String SOURCE_TYPE = "markdown";

	private static final Pattern HEADING = Pattern.compile("^(#{1,6})\\s+(.*?)\\s*$");
	private static final Pattern PARAGRAPH_BREAK = Pattern.compile("\\n\\s*\\n");
	private static final String PARAGRAPH_SEPARATOR = "\n\n";
	private static final String HEADING_PATH_SEPARATOR = " > ";

	private final int maxTokens;
	private final int maxChars;
	private final int overlapTokens;
	private final TokenEstimator tokens;

	public MarkdownChunker(ChunkProperties properties, TokenEstimator tokens) {
		this.maxTokens = properties.maxTokens();
		this.maxChars = properties.maxTokens() * properties.charsPerToken();
		this.overlapTokens = (int) ((long) properties.maxTokens() * properties.overlapPercent() / 100);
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
		for (Section section : parseSections(document.content())) {
			for (String text : packSection(section.headingLine(), section.body())) {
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
		boolean inFence = false;

		for (String line : content.split("\\R", -1)) {
			final String trimmed = line.strip();
			if (trimmed.startsWith("```") || trimmed.startsWith("~~~")) {
				inFence = !inFence;
				bodyLines.add(line);
				continue;
			}
			final Matcher heading = inFence ? null : HEADING.matcher(line);
			if (heading != null && heading.matches()) {
				addSection(sections, headingLine, headingPath, bodyLines);
				final int level = heading.group(1).length();
				titles[level] = heading.group(2);
				for (int deeper = level + 1; deeper < titles.length; deeper++) {
					titles[deeper] = null;
				}
				headingLine = trimmed;
				headingPath = joinHeadingPath(titles);
				bodyLines = new ArrayList<>();
			} else {
				bodyLines.add(line);
			}
		}
		addSection(sections, headingLine, headingPath, bodyLines);
		return sections;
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
		for (String title : titles) {
			if (title != null) {
				present.add(title);
			}
		}
		return String.join(HEADING_PATH_SEPARATOR, present);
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
		for (String paragraph : PARAGRAPH_BREAK.split(body)) {
			if (!paragraph.isBlank()) {
				paragraphs.addAll(fitParagraph(prefix, paragraph));
			}
		}
		if (paragraphs.isEmpty()) {
			return prefix.isEmpty() ? List.of() : List.of(prefix);
		}
		return pack(prefix, paragraphs);
	}

	/** Cuts a paragraph that is too long for a chunk into pieces that fit. */
	private List<String> fitParagraph(final String prefix, final String paragraph) {
		if (fits(prefix, List.of(paragraph))) {
			return List.of(paragraph);
		}
		final int room = maxChars - overhead(prefix);
		final List<String> pieces = new ArrayList<>();
		for (int start = 0; start < paragraph.length(); start += room) {
			pieces.add(paragraph.substring(start, Math.min(paragraph.length(), start + room)));
		}
		return pieces;
	}

	private List<String> pack(final String prefix, final List<String> paragraphs) {
		final List<String> texts = new ArrayList<>();
		List<String> current = new ArrayList<>();
		for (String paragraph : paragraphs) {
			if (!current.isEmpty() && !fits(prefix, append(current, paragraph))) {
				texts.add(render(prefix, current));
				current = overlapTail(prefix, current, paragraph);
			}
			current = append(current, paragraph);
		}
		if (!current.isEmpty()) {
			texts.add(render(prefix, current));
		}
		return texts;
	}

	/**
	 * The trailing paragraphs of a full chunk that the next chunk repeats. They must fit within the
	 * overlap budget, and together with the next paragraph they must still fit in one chunk.
	 */
	private List<String> overlapTail(final String prefix, final List<String> current, final String next) {
		List<String> tail = List.of();
		for (int i = current.size() - 1; i >= 0; i--) {
			List<String> candidate = prepend(current.get(i), tail);
			if (tokens.countTokens(String.join(PARAGRAPH_SEPARATOR, candidate)) > overlapTokens
					|| !fits(prefix, append(candidate, next))) {
				break;
			}
			tail = candidate;
		}
		return tail;
	}

	private boolean fits(final String prefix, final List<String> paragraphs) {
		return tokens.countTokens(render(prefix, paragraphs)) <= maxTokens;
	}

	private static String render(final String prefix, final List<String> paragraphs) {
		final String body = String.join(PARAGRAPH_SEPARATOR, paragraphs);
		return prefix.isEmpty() ? body : prefix + PARAGRAPH_SEPARATOR + body;
	}

	private static int overhead(final String prefix) {
		return prefix.isEmpty() ? 0 : prefix.length() + PARAGRAPH_SEPARATOR.length();
	}

	private static List<String> append(final List<String> list, final String item) {
		final List<String> result = new ArrayList<>(list);
		result.add(item);
		return result;
	}

	private static List<String> prepend(final String item, final List<String> list) {
		final List<String> result = new ArrayList<>(list.size() + 1);
		result.add(item);
		result.addAll(list);
		return result;
	}
}
