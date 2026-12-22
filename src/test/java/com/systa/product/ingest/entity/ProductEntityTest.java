package com.systa.product.ingest.entity;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class ProductEntityTest {

	@Test
	@DisplayName("Renders every declared field, with nested warranty and specs flattened, in a fixed order")
	void toText_allFields_rendersEveryFieldInFixedOrder() {
		Map<String, Object> specs = new LinkedHashMap<>();
		specs.put("processor", "8-core, up to 4.2 GHz");
		specs.put("weight_kg", 1.2);
		ProductEntity product = ProductEntity.builder()
				.mongoId("65f0c0ffee")
				.sku("NB-13-AIR")
				.name("NovaBook 13 Air")
				.category("laptops")
				.priceUsd(899.0)
				.inStock(true)
				.warrantyMonths(12)
				.extendedWarranty(new ProductEntity.ExtendedWarranty("NovaCare+", 2, 119.0))
				.specs(specs)
				.tags(List.of("laptop", "student", "portable"))
				.description("A light and portable 13-inch laptop.")
				.build();

		assertThat(product.toText()).isEqualTo(String.join("\n",
				"sku: NB-13-AIR",
				"name: NovaBook 13 Air",
				"category: laptops",
				"price_usd: 899.0",
				"in_stock: true",
				"warranty_months: 12",
				"extended_warranty.plan: NovaCare+",
				"extended_warranty.years: 2",
				"extended_warranty.price_usd: 119.0",
				"specs.processor: 8-core, up to 4.2 GHz",
				"specs.weight_kg: 1.2",
				"tags: laptop, student, portable",
				"description: A light and portable 13-inch laptop."));
	}

	@Test
	@DisplayName("Leaves out missing optional fields and an empty tag list")
	void toText_missingOptionalFields_areLeftOut() {
		ProductEntity product = ProductEntity.builder()
				.sku("TB-10")
				.name("Systa Tab 10")
				.tags(List.of())
				.build();

		assertThat(product.toText()).isEqualTo("sku: TB-10\nname: Systa Tab 10");
	}
}
