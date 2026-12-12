package com.systemDesign.service;

import java.util.Optional;

import org.springframework.stereotype.Service;

import com.systemDesign.entity.UrlEntity;
import com.systemDesign.repository.UrlRepository;

import io.github.resilience4j.retry.annotation.Retry;
import io.github.resilience4j.bulkhead.annotation.Bulkhead;

@Service
public class UrlLookupService {

    private final UrlRepository urlRepository;

    public UrlLookupService(UrlRepository urlRepository) {
        this.urlRepository = urlRepository;
    }

    @Retry(name = "databaseRead")
    @Bulkhead(
        name = "databaseRead",
        type = Bulkhead.Type.SEMAPHORE
    )
    public Optional<UrlEntity> findByShortCode(String shortCode) {
        return urlRepository.findByShortCode(shortCode);
    }
}