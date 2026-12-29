# Product Customer Support

Spring Boot service that prepares Systa Electronics' support knowledge base for a retrieval-augmented
generation (RAG) assistant. Documents from PDF files, Markdown files and MongoDB collections are read,
split into chunks, and (planned) embedded and searched so an assistant can answer customer questions from
them.

## Status

| Stage        | What it does                                                  | Status                |
|--------------|---------------------------------------------------------------|-----------------------|
| Ingestion    | Reads PDF, Markdown, FAQ and product sources into documents   | Done                  |
| Chunking     | Splits documents into chunks with metadata                    | Markdown done; PDF and database planned |
| Embedding    | Turns chunks into vectors                                     | Planned               |
| Retrieval    | Finds the chunks that answer a customer question              | Planned               |

## RAG pipeline

```
 PDF folder ──┐
 Markdown ────┼─► Ingestion ─► IngestedDocument ─► Chunking ─► IngestedChunk ─► Embedding ─► Vector store
 FAQ (Mongo) ─┤                                     │                                        │
 Products ────┘                                     └─ Markdown ✔   PDF (planned)            Retrieval
                                                       Database (planned)                     (planned)
```

Each stage has its own package under `src/main/java/com/systa/product`:

| Package    | Stage                                                                 |
|------------|-----------------------------------------------------------------------|
| `ingest`   | Reading the sources and building `IngestedDocument`s                  |
| `chunk`    | Splitting documents into `IngestedChunk`s                             |
| `model`    | The `IngestedDocument` and `IngestedChunk` records                    |

## 1. Ingestion

Ingestion reads every source and returns one `IngestedDocument` per file or per database record. An
`IngestedDocument` is text plus metadata.

| Source         | Read by                                  | One document per          | Metadata                                  |
|----------------|------------------------------------------|---------------------------|-------------------------------------------|
| PDF folder     | `IngestionService.ingestPdfDocuments()`  | File (whole text)         | `fileName`                                |
| Markdown folder| `IngestionService.ingestMarkdownDocuments()` | File                  | `fileName`                                |
| FAQ collection | `MongoIngestionService.ingestFaqDocuments()` | FAQ record            | `collectionName`, `category` when present |
| Products       | `MongoIngestionService.ingestProductDocuments()` | Product record    | `collectionName`, `category` when present |

- **`IngestOrchestration`** combines the sources. `ingest()` reads every source in the order above.
  `ingest(source, name)` reads one source: a file name for PDF and Markdown, or a collection name for FAQ
  and products.
- **Folder and file safety:** configured folders must sit inside the project root, including after
  symbolic links are followed. File names passed in must sit directly in their folder, have the right
  extension, and be regular files, not symbolic links.
- **PDF text** is extracted with Apache PDFBox. Each PDF becomes one document holding all of its text.
  Per-page documents are planned (see PDF chunking below).
- **Records** use their `toText()` method to produce the document text. Products and FAQs with no category
  simply have no `category` metadata.

The JSON files in `data/json` (`faqs.json`, `products.json`) are seed data. No code in the project reads
them; the FAQ and product collections are read from MongoDB.

## 2. Chunking

Chunking splits each document into `IngestedChunk`s, each at most `ingest.chunk.max-tokens` estimated
tokens long. Chunk size is estimated from characters, not counted with a tokenizer:
`ceil(characters / chars-per-token)`.

Every chunk has an id (`<source>#<index>`), text, and metadata. Its metadata always includes `fileName`,
`sourceType` and `chunkIndex`. Other keys depend on the source.

### Markdown chunking (done)

`MarkdownChunker` (`com.systa.product.chunk`) works in these steps:

1. **Sections by heading.** The document is divided at each heading (`#` to `######`). A heading inside a
   fenced code block does not start a section.
2. **Paragraph packing.** Each section is packed into chunks along blank-line paragraph boundaries.
3. **Hard cuts.** A paragraph longer than a chunk is cut at the last whitespace before the limit. It is
   cut at the limit only when there is no whitespace, so words stay whole.
4. **Heading line repeated.** Each chunk starts with its section's heading line, so it keeps its context
   when retrieved alone. If the heading line alone would take more than half a chunk, it is left out and
   the body is packed without it.
5. **Overlap.** Neighbouring chunks of a section share trailing paragraphs of the previous chunk, up to
   `ingest.chunk.overlap-percent` of the chunk size.
6. **Text before the first heading** becomes its own chunks, with no heading path.

Markdown chunk metadata:

| Key           | Value                                                                                       |
|---------------|---------------------------------------------------------------------------------------------|
| `fileName`    | Source file name                                                                            |
| `sourceType`  | `markdown`                                                                                  |
| `chunkIndex`  | Position of the chunk in the document, counted from 0                                       |
| `headingPath` | Heading titles joined with ` > ` (for example `Returns > Refunds`). Left out when there is no heading. |

Heading titles are capped at 200 characters and heading paths at 512 characters; a shortened value ends
with `…`. The heading line in the chunk text is not capped.

Edge cases:
- **Unclosed fence:** a fence with no closing line runs to the end of the document, so later headings are
  not detected.
- **Fence closing:** a fence closes only on a line with the same marker (` or ~), at least as many
  characters as the opener, and nothing after the marker.
- **Blank content** produces no chunks.
- **Invalid input:** a `null` document, or one with no `fileName` metadata, is rejected.

### PDF chunking (planned)

Planned as `PdfChunker`:
- Read one document per page, so each chunk knows its page number (`pageNumber` metadata). This changes
  `FileDocumentReader.readPdf` and its tests.
- Split each page on paragraph and sentence boundaries, with overlap.
- Strip repeated headers and footers, after checking against the real PDFs in `data/pdf`.

### Database record chunking (planned)

Planned as `RecordChunker`:
- One chunk per FAQ or product record, using the same `toText()` text that ingestion produces.
- Split a record only when it is longer than the chunk limit.
- Ids use the record key: `faqId` for FAQs and `sku` for products, plus the chunk index. Metadata includes
  `recordId`, `collectionName` and `category`.

### Chunk settings

Set in `src/main/resources/application.yaml` under `ingest.chunk`:

```yaml
ingest:
  chunk:
    max-tokens: 400        # largest chunk, in estimated tokens (1 to 8192)
    overlap-percent: 15    # overlap as a percentage of max-tokens (0 to 99)
    chars-per-token: 4     # token estimate, in characters per token (1 to 10)
```

Values out of range fail at startup, for example `ingest.chunk.max-tokens must be from 1 to 8192: 0`.

Chunking classes: `MarkdownChunker`, `TokenEstimator`, `config.ChunkProperties` (binds and validates the
settings), `config.ChunkingConfiguration` (enables them), and the `model.IngestedChunk` record.

## 3. Embedding (planned)

Not implemented yet. Each chunk's text will be sent to an OpenAI embedding model, and the vectors stored
with the chunk id and metadata. The OpenAI starter (`spring-ai-starter-model-openai`) is already in the
POM, and `spring.ai.openai.api-key` reads the `OPENAI_API_KEY` environment variable. The vector store is
not chosen yet.

## 4. Retrieval (planned)

Not implemented yet. For a customer question, the service will embed the question, find the closest
chunks, and pass them to the chat model (`spring.ai.openai.chat.options.model`, set by `OPENAI_CHAT_MODEL`)
to write the answer. Retrieved chunks will carry their metadata, so answers can point to the source file,
page or record.

## Configuration

| Property                          | Default                          | Purpose                                              |
|-----------------------------------|----------------------------------|------------------------------------------------------|
| `MONGODB_URI` (env)               | `mongodb://localhost:27017/product_support` | MongoDB connection (`spring.mongodb.uri`)   |
| `OPENAI_API_KEY` (env)            | empty                            | OpenAI key. Never commit a real key.                 |
| `OPENAI_CHAT_MODEL` (env)         | `gpt-6-luna`                     | Chat model for answers (planned retrieval)           |
| `ingest.pdf-folder`               | `data/pdf`                       | PDF source folder, inside the project root           |
| `ingest.markdown-folder`          | `data/markdown`                  | Markdown source folder, inside the project root      |
| `ingest.chunk.*`                  | see Chunk settings               | Chunk size, overlap and token estimate               |
| Management port                   | `8081`                           | Actuator health endpoint only                        |

Tests use `src/test/resources/application.properties`, which points the ingest folders at fixtures in
`src/test/resources/ingest-data`, so tests never read `data/`.

## Project layout

```
data/                   source documents: pdf/, markdown/, json/ (seed data, not read by code)
src/main/java/com/systa/product/
  ingest/               sources, ingestion services, Mongo entities and repositories
  chunk/                MarkdownChunker, TokenEstimator, chunk config
  model/                IngestedDocument, IngestedChunk
src/test/              unit and integration tests for each package
```

## Running and testing

Requires Java 25 and MongoDB at the URI above (integration tests use an embedded MongoDB).

```bash
./mvnw test
```

## History

Ingestion (merged earlier) and chunking were added in steps, each on its own branch and pull request:

1. **Ingestion:** PDF, Markdown, FAQ and product sources, with path safety checks, and category metadata.
2. **Chunking step 1:** `TokenEstimator` and the `ingest.chunk` settings with validation.
3. **Chunking step 2:** `IngestedChunk` record and metadata keys; chunk classes moved into the `chunk` package.
4. **Chunking step 3:** `MarkdownChunker`, with review fixes: a simpler heading regex, heading titles and
   paths capped at 200 and 512 characters, fence closing on the same marker with at least the same length,
   hard cuts at whitespace, packing by character count checked against the estimator, integration-test
   fixtures loaded from the test classpath, and `final` on parameters and locals in the chunking files.

Next: chunking step 4 (`RecordChunker` for FAQ and product records).
