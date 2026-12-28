package com.systa.product.ingest;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Locale;

import com.systa.product.model.IngestedDocument;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

/**
 * Ingests the PDF and Markdown folders of the knowledge base, or one file from either folder.
 * Each method reads through {@link FileDocumentReader}.
 * Configured folders must be subfolders of the project root; anything else fails at startup.
 */
@Service
public class IngestionService {

	private static final Path PROJECT_ROOT = Path.of("").toAbsolutePath().normalize();
	private static final List<String> PDF_EXTENSIONS = List.of("pdf");
	private static final List<String> MARKDOWN_EXTENSIONS = List.of("md", "markdown");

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
	 * Reads one PDF file from the PDF folder.
	 *
	 * @param fileName the file name, for example {@code returns-policy.pdf}; it must sit directly in the PDF folder
	 * @return a list with the one document for the file
	 * @throws IllegalArgumentException if the name is blank, is not a PDF file name, names a path outside the
	 *                                  folder, or the file is missing or a symbolic link
	 */
	public List<IngestedDocument> ingestPdfFile(String fileName) {
		return List.of(reader.readPdf(resolveFile(pdfFolder, fileName, PDF_EXTENSIONS)));
	}

	/**
	 * Reads one Markdown file from the Markdown folder.
	 *
	 * @param fileName the file name, for example {@code faq.md}; it must sit directly in the Markdown folder
	 * @return a list with the one document for the file
	 * @throws IllegalArgumentException if the name is blank, is not a Markdown file name, names a path outside the
	 *                                  folder, or the file is missing or a symbolic link
	 */
	public List<IngestedDocument> ingestMarkdownFile(String fileName) {
		return List.of(reader.readMarkdown(resolveFile(markdownFolder, fileName, MARKDOWN_EXTENSIONS)));
	}

	/**
	 * Resolves a bare file name against its folder. Names with a path separator or a {@code ..} segment,
	 * absolute names, and names with another extension are rejected before any file is touched.
	 */
	private static Path resolveFile(Path folder, String fileName, List<String> extensions) {
		if (fileName == null || fileName.isBlank()) {
			throw new IllegalArgumentException("file name must not be blank");
		}
		Path file = folder.resolve(fileName).normalize();
		if (!folder.equals(file.getParent())) {
			throw new IllegalArgumentException("File must sit directly in " + folder + ": " + fileName);
		}
		String lower = fileName.toLowerCase(Locale.ROOT);
		if (extensions.stream().noneMatch(extension -> lower.endsWith("." + extension))) {
			throw new IllegalArgumentException("Unsupported file type for " + fileName + ", expected one of " + extensions);
		}
		return file;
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
