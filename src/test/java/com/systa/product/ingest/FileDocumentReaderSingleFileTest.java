package com.systa.product.ingest;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Map;

import com.systa.product.model.IngestedDocument;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class FileDocumentReaderSingleFileTest {

	private final FileDocumentReader reader = new FileDocumentReader();

	@Test
	@DisplayName("Reads one Markdown file with its content and file name")
	void readMarkdown_regularFile_returnsContentAndFileName(@TempDir Path folder) throws IOException {
		Path file = Files.writeString(folder.resolve("shipping.md"), "# Shipping\n");

		IngestedDocument result = reader.readMarkdown(file);

		assertThat(result).isEqualTo(new IngestedDocument("# Shipping\n", Map.of("fileName", "shipping.md")));
	}

	@Test
	@DisplayName("Rejects a Markdown path that does not exist")
	void readMarkdown_missingFile_isRejected(@TempDir Path folder) {
		Path missing = folder.resolve("missing.md");

		assertThatThrownBy(() -> reader.readMarkdown(missing))
				.isInstanceOf(IllegalArgumentException.class)
				.hasMessage("Not a regular file (missing, or a symbolic link): " + missing);
	}

	@Test
	@DisplayName("Rejects a Markdown path that is a symbolic link, even when the target is a regular file")
	void readMarkdown_symbolicLink_isRejected(@TempDir Path folder) throws IOException {
		Path target = Files.writeString(folder.resolve("real.md"), "# Real\n");
		Path link = Files.createSymbolicLink(folder.resolve("link.md"), target);

		assertThatThrownBy(() -> reader.readMarkdown(link))
				.isInstanceOf(IllegalArgumentException.class)
				.hasMessage("Not a regular file (missing, or a symbolic link): " + link);
	}

	@Test
	@DisplayName("Rejects a PDF path that does not exist before opening anything")
	void readPdf_missingFile_isRejected(@TempDir Path folder) {
		Path missing = folder.resolve("missing.pdf");

		assertThatThrownBy(() -> reader.readPdf(missing))
				.isInstanceOf(IllegalArgumentException.class)
				.hasMessage("Not a regular file (missing, or a symbolic link): " + missing);
	}
}
