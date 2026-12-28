package com.systa.product.ingest;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.LinkOption;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.stream.Stream;

import com.systa.product.model.IngestedDocument;
import lombok.extern.slf4j.Slf4j;

import org.apache.pdfbox.Loader;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.text.PDFTextStripper;
import org.springframework.stereotype.Component;

/**
 * Reads PDF and Markdown files from a folder (including its sub-folders) into {@link IngestedDocument}s.
 * Each document's metadata holds the file name. Files with other extensions are skipped.
 */
@Slf4j
@Component
public class FileDocumentReader {

	private static final String PDF_EXTENSION = "pdf";
	private static final List<String> MARKDOWN_EXTENSIONS = List.of("md", "markdown");

	/**
	 * Reads every supported file under the folder, ordered by path.
	 *
	 * @param folder the folder to read
	 * @return one document per supported file, never null
	 * @throws IllegalArgumentException if {@code folder} is not an existing directory
	 * @throws UncheckedIOException     if a file cannot be listed or read
	 */
	public List<IngestedDocument> readFolder(Path folder) {
		if (!Files.isDirectory(folder)) {
			throw new IllegalArgumentException("Not a directory: " + folder);
		}
		List<Path> files = listFiles(folder);
		List<IngestedDocument> documents = new ArrayList<>();
		for (Path file : files) {
			String extension = extensionOf(file);
			if (PDF_EXTENSION.equals(extension)) {
				documents.add(readPdf(file));
			} else if (MARKDOWN_EXTENSIONS.contains(extension)) {
				documents.add(readMarkdown(file));
			} else {
				log.warn("Skipping unsupported file {}", file);
			}
		}
		return documents;
	}

	private List<Path> listFiles(Path folder) {
		try (Stream<Path> paths = Files.walk(folder)) {
			return paths.filter(this::isRegularFileNotLink).sorted().toList();
		} catch (IOException e) {
			throw new UncheckedIOException("Failed to list files in " + folder, e);
		}
	}

	/**
	 * Symbolic links are skipped rather than followed, so a link cannot make the reader
	 * read a file or folder outside the ingest folder.
	 */
	private boolean isRegularFileNotLink(Path path) {
		if (Files.isSymbolicLink(path)) {
			log.warn("Skipping symbolic link {}", path);
			return false;
		}
		return Files.isRegularFile(path, LinkOption.NOFOLLOW_LINKS);
	}

	/**
	 * Reads one PDF file.
	 *
	 * @param file the PDF file to read
	 * @return the document with the file's extracted text and file name
	 * @throws IllegalArgumentException if {@code file} is missing, is not a regular file, or is a symbolic link
	 * @throws UncheckedIOException     if the file cannot be read or is not a valid PDF
	 */
	public IngestedDocument readPdf(Path file) {
		requireRegularFile(file);
		try (PDDocument pdf = Loader.loadPDF(file.toFile())) {
			return toDocument(new PDFTextStripper().getText(pdf), file);
		} catch (IOException e) {
			throw new UncheckedIOException("Failed to read PDF " + file, e);
		}
	}

	/**
	 * Reads one Markdown file as UTF-8.
	 *
	 * @param file the Markdown file to read
	 * @return the document with the file's text and file name
	 * @throws IllegalArgumentException if {@code file} is missing, is not a regular file, or is a symbolic link
	 * @throws UncheckedIOException     if the file cannot be read
	 */
	public IngestedDocument readMarkdown(Path file) {
		requireRegularFile(file);
		try {
			return toDocument(Files.readString(file, StandardCharsets.UTF_8), file);
		} catch (IOException e) {
			throw new UncheckedIOException("Failed to read Markdown file " + file, e);
		}
	}

	private void requireRegularFile(Path file) {
		if (!isRegularFileNotLink(file)) {
			throw new IllegalArgumentException("Not a regular file (missing, or a symbolic link): " + file);
		}
	}

	private IngestedDocument toDocument(String content, Path file) {
		return new IngestedDocument(content,
				Map.of(IngestedDocument.METADATA_FILE_NAME, file.getFileName().toString()));
	}

	private String extensionOf(Path file) {
		String name = file.getFileName().toString();
		int dot = name.lastIndexOf('.');
		return dot < 0 ? "" : name.substring(dot + 1).toLowerCase(Locale.ROOT);
	}
}
