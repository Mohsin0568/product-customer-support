package com.systa.product.ingest.repository;

import com.systa.product.ingest.entity.FaqEntity;
import org.springframework.data.mongodb.repository.MongoRepository;

public interface FaqRepository extends MongoRepository<FaqEntity, String> {
}
