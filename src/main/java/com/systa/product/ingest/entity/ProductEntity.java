package com.systa.product.ingest.entity;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;
import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.mapping.Document;
import org.springframework.data.mongodb.core.mapping.Field;

/**
 * One record of the {@code products} collection. Only the fields declared here are read and rendered.
 */
@Document(collection = ProductEntity.COLLECTION)
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ProductEntity {

	public static final String COLLECTION = "products";

	@Id
	private String mongoId;

	private String sku;

	private String name;

	private String category;

	@Field("price_usd")
	private Double priceUsd;

	@Field("in_stock")
	private Boolean inStock;

	@Field("warranty_months")
	private Integer warrantyMonths;

	@Field("extended_warranty")
	private ExtendedWarranty extendedWarranty;

	private Map<String, Object> specs;

	private List<String> tags;

	private String description;

	@Data
	@Builder
	@NoArgsConstructor
	@AllArgsConstructor
	public static class ExtendedWarranty {

		private String plan;

		private Integer years;

		@Field("price_usd")
		private Double priceUsd;
	}

	/**
	 * The text used for retrieval: one {@code key: value} line per non-null field.
	 * Specs are written as {@code specs.<name>} lines, in stored order.
	 */
	public String toText() {
		List<String> lines = new ArrayList<>();
		TextLines.add(lines, "sku", sku);
		TextLines.add(lines, "name", name);
		TextLines.add(lines, "category", category);
		TextLines.add(lines, "price_usd", priceUsd);
		TextLines.add(lines, "in_stock", inStock);
		TextLines.add(lines, "warranty_months", warrantyMonths);
		if (extendedWarranty != null) {
			TextLines.add(lines, "extended_warranty.plan", extendedWarranty.getPlan());
			TextLines.add(lines, "extended_warranty.years", extendedWarranty.getYears());
			TextLines.add(lines, "extended_warranty.price_usd", extendedWarranty.getPriceUsd());
		}
		if (specs != null) {
			specs.forEach((name, value) -> TextLines.add(lines, "specs." + name, value));
		}
		if (tags != null && !tags.isEmpty()) {
			TextLines.add(lines, "tags", String.join(", ", tags));
		}
		TextLines.add(lines, "description", description);
		return String.join("\n", lines);
	}
}
