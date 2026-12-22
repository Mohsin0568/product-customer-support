package com.systa.product.ingest;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

import com.systa.product.model.IngestedDocument;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

/**
 * Ingests the PDF and Markdown folders of the knowledge base.
 * Each method reads one exact folder through {@link FileDocumentReader}.
 * Configured folders must be subfolders of the project root; anything else fails at startup.
 */
@Service
public class IngestionService {

	private static final Path PROJECT_ROOT = Path.of("").toAbsolutePath().normalize();

	private final FileDocumentReader reader;
	private final Path pdfFolder;
	private final Path markdownFolder;

	public IngestionService(FileDocumentReader reader,
			@Value("${ingest.pdf-folder:data/pdf}") String pdfFolder,
			@Value("${ingest.markdown-folder:data/markdown}") String markdownFolder) {
		this.reader = reader;
		this.pdfFolder = confine("ingest.pdf-folder", pdfFolder);
		this.markdownFolder = confine("ingest.markdown-folder", markdownFolder);
	}

	/**
	 * Reads every file in the PDF folder.
	 *
	 * @return one document per PDF file
	 */
	public List<IngestedDocument> ingestPdfDocuments() {
		return reader.readFolder(pdfFolder);
	}

	/**
	 * Reads every file in the Markdown folder.
	 *
	 * @return one document per Markdown file
	 */
	public List<IngestedDocument> ingestMarkdownDocuments() {
		return reader.readFolder(markdownFolder);
	}

	/**
	 * Resolves a configured folder against the project root and rejects blank values, paths that
	 * escape the root (absolute paths or {@code ../} segments), the root itself, and folders whose
	 * real location (after following symbolic links) is outside the root.
	 */
	private static Path confine(String property, String configured) {
		if (configured == null || configured.isBlank()) {
			throw new IllegalArgumentException(property + " must not be blank");
		}
		Path resolved = PROJECT_ROOT.resolve(configured).normalize();
		if (!resolved.startsWith(PROJECT_ROOT) || resolved.equals(PROJECT_ROOT)) {
			throw new IllegalArgumentException(
					property + " must be a folder inside the project root: " + configured);
		}
		if (Files.exists(resolved) && !isInsideProjectRoot(resolved)) {
			throw new IllegalArgumentException(
					property + " must resolve to a folder inside the project root: " + configured);
		}
		return resolved;
	}

	private static boolean isInsideProjectRoot(Path folder) {
		try {
			Path realFolder = folder.toRealPath();
			Path realRoot = PROJECT_ROOT.toRealPath();
			return realFolder.startsWith(realRoot) && !realFolder.equals(realRoot);
		} catch (IOException e) {
			throw new UncheckedIOException("Failed to resolve real path of " + folder, e);
		}
	}
}
