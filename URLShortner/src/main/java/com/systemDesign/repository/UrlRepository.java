package com.systemDesign.repository;

import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;
import com.systemDesign.entity.UrlEntity;

public interface UrlRepository extends JpaRepository<UrlEntity, Long> {

    Optional<UrlEntity> findByShortCode(String shortCode);

    Optional<UrlEntity> findFirstByOriginalUrlOrderByIdDesc(String originalUrl);

    boolean existsByShortCode(String shortCode);
}