package com.systa.product.ingest;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;

import com.systa.product.model.IngestedDocument;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.pdmodel.PDPage;
import org.apache.pdfbox.pdmodel.PDPageContentStream;
import org.apache.pdfbox.pdmodel.font.PDType1Font;
import org.apache.pdfbox.pdmodel.font.Standard14Fonts;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class FileDocumentReaderTest {

	@TempDir
	Path dataFolder;

	@TempDir
	Path outsideFolder;

	private final FileDocumentReader reader = new FileDocumentReader();

	@Test
	@DisplayName("Skips symbolic links and does not read their targets")
	void readFolder_symbolicLinks_areSkippedAndTheirTargetsAreNotRead() throws IOException {
		Path secret = outsideFolder.resolve("secret.md");
		Files.writeString(secret, "private content", StandardCharsets.UTF_8);
		Files.writeString(dataFolder.resolve("faq.md"), "# FAQ", StandardCharsets.UTF_8);
		Files.createSymbolicLink(dataFolder.resolve("linked.md"), secret);
		Files.createSymbolicLink(dataFolder.resolve("linked-folder"), outsideFolder);

		List<IngestedDocument> result = reader.readFolder(dataFolder);

		assertThat(result).containsExactly(new IngestedDocument("# FAQ", Map.of("fileName", "faq.md")));
	}

	@Test
	@DisplayName("Returns content and file name for a Markdown file")
	void readFolder_markdownFile_returnsContentAndFileName() throws IOException {
		Files.writeString(dataFolder.resolve("faq.md"), "# FAQ\nHow do I reset my password?", StandardCharsets.UTF_8);

		List<IngestedDocument> result = reader.readFolder(dataFolder);

		assertThat(result).containsExactly(
				new IngestedDocument("# FAQ\nHow do I reset my password?", Map.of("fileName", "faq.md")));
	}

	@Test
	@DisplayName("Returns extracted text and file name for a PDF file")
	void readFolder_pdfFile_returnsExtractedTextAndFileName() throws IOException {
		writePdf(dataFolder.resolve("returns.pdf"), "Refunds are issued within 30 days");

		List<IngestedDocument> result = reader.readFolder(dataFolder);

		assertThat(result).containsExactly(
				new IngestedDocument("Refunds are issued within 30 days\n", Map.of("fileName", "returns.pdf")));
	}

	@Test
	@DisplayName("Supports upper-case file extensions")
	void readFolder_uppercaseExtensions_areSupported() throws IOException {
		Files.writeString(dataFolder.resolve("NOTES.MD"), "upper case markdown", StandardCharsets.UTF_8);
		writePdf(dataFolder.resolve("GUIDE.PDF"), "upper case pdf");

		List<IngestedDocument> result = reader.readFolder(dataFolder);

		assertThat(result).containsExactly(
				new IngestedDocument("upper case pdf\n", Map.of("fileName", "GUIDE.PDF")),
				new IngestedDocument("upper case markdown", Map.of("fileName", "NOTES.MD")));
	}

	@Test
	@DisplayName("Reads supported files in sub-folders in path order")
	void readFolder_nestedFolders_readsAllSupportedFilesInPathOrder() throws IOException {
		Files.createDirectories(dataFolder.resolve("sub"));
		Files.writeString(dataFolder.resolve("b.md"), "bravo", StandardCharsets.UTF_8);
		Files.writeString(dataFolder.resolve("sub").resolve("a.md"), "alpha", StandardCharsets.UTF_8);

		List<IngestedDocument> result = reader.readFolder(dataFolder);

		assertThat(result).containsExactly(
				new IngestedDocument("bravo", Map.of("fileName", "b.md")),
				new IngestedDocument("alpha", Map.of("fileName", "a.md")));
	}

	@Test
	@DisplayName("Skips files with unsupported extensions")
	void readFolder_unsupportedFiles_areSkipped() throws IOException {
		Files.writeString(dataFolder.resolve("notes.txt"), "plain text", StandardCharsets.UTF_8);
		Files.writeString(dataFolder.resolve("data.json"), "{}", StandardCharsets.UTF_8);
		Files.writeString(dataFolder.resolve("README"), "no extension", StandardCharsets.UTF_8);

		List<IngestedDocument> result = reader.readFolder(dataFolder);

		assertThat(result).isEmpty();
	}

	@Test
	@DisplayName("Returns an empty list for an empty folder")
	void readFolder_emptyFolder_returnsEmptyList() {
		List<IngestedDocument> result = reader.readFolder(dataFolder);

		assertThat(result).isEmpty();
	}

	@Test
	@DisplayName("Throws IllegalArgumentException when the path is not a directory")
	void readFolder_pathIsNotADirectory_throwsIllegalArgumentException() throws IOException {
		Path file = dataFolder.resolve("faq.md");
		Files.writeString(file, "content", StandardCharsets.UTF_8);

		assertThatThrownBy(() -> reader.readFolder(file))
				.isInstanceOf(IllegalArgumentException.class)
				.hasMessageContaining("Not a directory");
	}

	@Test
	@DisplayName("Throws UncheckedIOException naming the file when a PDF is corrupt")
	void readFolder_corruptPdf_throwsUncheckedIoExceptionNamingTheFile() throws IOException {
		Path corrupt = dataFolder.resolve("broken.pdf");
		Files.writeString(corrupt, "this is not a pdf", StandardCharsets.UTF_8);

		assertThatThrownBy(() -> reader.readFolder(dataFolder))
				.isInstanceOf(UncheckedIOException.class)
				.hasMessageContaining("broken.pdf");
	}

	private static void writePdf(Path target, String text) throws IOException {
		try (PDDocument document = new PDDocument()) {
			PDPage page = new PDPage();
			document.addPage(page);
			try (PDPageContentStream stream = new PDPageContentStream(document, page)) {
				stream.beginText();
				stream.setFont(new PDType1Font(Standard14Fonts.FontName.HELVETICA), 12);
				stream.newLineAtOffset(50, 700);
				stream.showText(text);
				stream.endText();
			}
			document.save(target.toFile());
		}
	}
}
