# Product Customer Support

Spring Boot service for the customer-support RAG pipeline. This README covers the Markdown chunking
step of the ingestion pipeline.

## Markdown chunking

`MarkdownChunker` (`com.systa.product.chunk`) turns a Markdown document read by `FileDocumentReader`
into `IngestedChunk`s ready for embedding. Each chunk is at most `ingest.chunk.max-tokens` estimated tokens.

### How a document is split

1. **Sections by heading.** The document is divided at each Markdown heading (`#` to `######`). A heading
   inside a fenced code block does not start a section.
2. **Paragraph packing.** Each section is packed into chunks along blank-line paragraph boundaries.
3. **Hard cuts.** A paragraph longer than a chunk is cut at the last whitespace before the limit, so words
   stay whole. It is cut at the limit only when the window has no whitespace.
4. **Heading line repeated.** Each chunk starts with its section's heading line, so a chunk keeps its
   context when retrieved alone. If the heading line alone would take more than half a chunk, it is left
   out of the chunks and the body is packed without it.
5. **Overlap.** Neighbouring chunks of the same section share trailing paragraphs of the previous chunk,
   up to `ingest.chunk.overlap-percent` of the chunk size.
6. **Text before the first heading** becomes its own chunks, with no heading path.

### Chunk shape

- **Id:** `<fileName>#<chunkIndex>`, for example `faq.md#0`. The index counts from 0 across the whole document.
- **Text:** the heading line (if any), a blank line, then the paragraphs.
- **Metadata:**

| Key           | Value                                                                              |
|---------------|------------------------------------------------------------------------------------|
| `fileName`    | Source file name                                                                   |
| `sourceType`  | `markdown`                                                                         |
| `chunkIndex`  | Position of the chunk in the document                                              |
| `headingPath` | Heading titles joined with ` > ` (for example `Returns > Refunds`). Omitted when there is no heading. |

- **Length limits on the heading path:** each title is capped at 200 characters and the full path at
  512 characters. A shortened value ends with `…`. The heading line in the chunk text is not capped.

### Token estimate

Tokens are estimated, not counted with a tokenizer: `ceil(characters / chars-per-token)`. The packing
works in characters: a chunk may hold `max-tokens × chars-per-token` characters, which gives the same
result as the estimate. Each finished chunk is checked with the estimator, and the chunker throws
`IllegalStateException` if a chunk is over the limit. That check should never fail.

### Configuration

Set in `src/main/resources/application.yaml` under `ingest.chunk`:

```yaml
ingest:
  chunk:
    max-tokens: 400        # largest chunk, in estimated tokens (1 to 8192)
    overlap-percent: 15    # overlap as a percentage of max-tokens (0 to 99)
    chars-per-token: 4     # token estimate, in characters per token (1 to 10)
```

Values out of range fail at startup with a message such as
`ingest.chunk.max-tokens must be from 1 to 8192: 0`.

### Classes

| Class                         | Role                                                                  |
|-------------------------------|-----------------------------------------------------------------------|
| `MarkdownChunker`             | Splits a Markdown `IngestedDocument` into `IngestedChunk`s            |
| `TokenEstimator`              | Estimates tokens from characters                                      |
| `config.ChunkProperties`      | Binds and validates `ingest.chunk`                                    |
| `config.ChunkingConfiguration`| Enables `ChunkProperties`                                             |
| `model.IngestedChunk`         | Chunk record, with metadata key constants                             |

### Edge cases

- **Unclosed fence:** a fence with no closing line runs to the end of the document. The text after it stays
  in one section, and headings after it are not detected.
- **Fence closing rule:** a fence closes only on a line with the same marker character (` or ~), at least
  as many characters as the opener, and nothing after the marker.
- **Blank content:** a document with only whitespace produces no chunks.
- **Missing input:** a `null` document, or a document with no `fileName` metadata, is rejected.

### Tests

- Unit: `MarkdownChunkerTest` covers sections, heading paths, paragraph packing, overlap, fences, hard cuts
  at whitespace and at the limit, the exact token boundary, truncation, and invalid input.
- Unit: `TokenEstimatorTest`, `ChunkPropertiesTest`, `ChunkingConfigurationTest`, `IngestedChunkTest`.
- Integration: `MarkdownChunkerIntegrationTest` reads the fixtures in `src/test/resources/ingest-data/markdown`
  with the real `FileDocumentReader` and the Spring-wired chunker.

Run the tests with:

```bash
./mvnw test
```

## History

The chunking work was added in steps, each on its own branch and pull request:

1. **Step 1:** `TokenEstimator` and the `ingest.chunk` settings with validation.
2. **Step 2:** `IngestedChunk` record and metadata keys; chunk classes moved into the `chunk` package.
3. **Step 3:** `MarkdownChunker`. Review fixes followed, including:
   - a simpler heading regex, to avoid slow matching on long whitespace runs;
   - heading titles and paths capped at 200 and 512 characters;
   - fence closing only on the same marker with at least the same length;
   - hard cuts at the last whitespace before the limit;
   - packing by running character count, checked against the estimator;
   - integration-test fixtures loaded from the test classpath;
   - `final` on parameters and locals in the chunking files.
