package com.systa.product.ingest.entity;

import java.util.ArrayList;
import java.util.List;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;
import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.mapping.Document;
import org.springframework.data.mongodb.core.mapping.Field;

/**
 * One record of the {@code faq} collection. Only the fields declared here are read and rendered.
 */
@Document(collection = FaqEntity.COLLECTION)
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class FaqEntity {

	public static final String COLLECTION = "faq";

	@Id
	private String mongoId;

	@Field("id")
	private String faqId;

	private String category;

	private String question;

	private String answer;

	@Field("related_sku")
	private String relatedSku;

	/**
	 * The text used for retrieval: one {@code key: value} line per non-null field.
	 */
	public String toText() {
		List<String> lines = new ArrayList<>();
		TextLines.add(lines, "id", faqId);
		TextLines.add(lines, "category", category);
		TextLines.add(lines, "question", question);
		TextLines.add(lines, "answer", answer);
		TextLines.add(lines, "related_sku", relatedSku);
		return String.join("\n", lines);
	}
}
