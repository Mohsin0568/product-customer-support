package com.systa.product.chunk.config;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;

class ChunkingConfigurationTest {

	private final ApplicationContextRunner runner = new ApplicationContextRunner()
			.withUserConfiguration(ChunkingConfiguration.class);

	@Test
	@DisplayName("Binds the documented defaults when no chunk settings are given")
	void chunkProperties_noSettings_bindsDefaults() {
		runner.run(context -> assertThat(context.getBean(ChunkProperties.class))
				.isEqualTo(new ChunkProperties(400, 15, 4)));
	}

	@Test
	@DisplayName("Binds chunk settings given under ingest.chunk")
	void chunkProperties_customSettings_bindsThem() {
		runner.withPropertyValues(
						"ingest.chunk.max-tokens=200",
						"ingest.chunk.overlap-percent=10",
						"ingest.chunk.chars-per-token=3")
				.run(context -> assertThat(context.getBean(ChunkProperties.class))
						.isEqualTo(new ChunkProperties(200, 10, 3)));
	}

	@Test
	@DisplayName("Fails startup when a chunk setting is out of range")
	void chunkProperties_zeroMaxTokens_failsStartup() {
		runner.withPropertyValues("ingest.chunk.max-tokens=0")
				.run(context -> assertThat(context).hasFailed()
						.getFailure()
						.hasRootCauseInstanceOf(IllegalArgumentException.class)
						.hasRootCauseMessage("ingest.chunk.max-tokens must be from 1 to 8192: 0"));
	}
}
