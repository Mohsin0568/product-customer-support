package com.systa.product.ingest.chunk;

import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Configuration;

/**
 * Registers the {@link ChunkProperties} read from {@code ingest.chunk}.
 */
@Configuration
@EnableConfigurationProperties(ChunkProperties.class)
public class ChunkingConfiguration {
}
