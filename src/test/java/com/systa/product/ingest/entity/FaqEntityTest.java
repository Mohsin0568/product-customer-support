package com.systa.product.ingest.entity;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class FaqEntityTest {

	@Test
	@DisplayName("Renders every declared field as one line in a fixed order")
	void toText_allFields_oneLinePerFieldInFixedOrder() {
		FaqEntity faq = FaqEntity.builder()
				.mongoId("65f0c0ffee")
				.faqId("FAQ-001")
				.category("shipping")
				.question("Is shipping free?")
				.answer("Standard shipping is free on orders of $50 or more.")
				.relatedSku("NB-14-PRO")
				.build();

		assertThat(faq.toText()).isEqualTo(String.join("\n",
				"id: FAQ-001",
				"category: shipping",
				"question: Is shipping free?",
				"answer: Standard shipping is free on orders of $50 or more.",
				"related_sku: NB-14-PRO"));
	}

	@Test
	@DisplayName("Leaves out the Mongo _id and null fields")
	void toText_mongoIdAndNullFields_areLeftOut() {
		FaqEntity faq = FaqEntity.builder()
				.mongoId("65f0c0ffee")
				.faqId("FAQ-002")
				.question("How long is express shipping?")
				.build();

		assertThat(faq.toText()).isEqualTo("id: FAQ-002\nquestion: How long is express shipping?");
	}
}
