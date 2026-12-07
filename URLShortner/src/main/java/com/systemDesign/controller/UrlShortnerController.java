package com.systemDesign.controller;

import java.net.URI;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

import com.systemDesign.dto.ShortenUrlRequest;
import com.systemDesign.dto.ShortenUrlResponse;
import com.systemDesign.kafka.ClickEventProducer;
import com.systemDesign.service.UrlShortnerService;

import jakarta.validation.Valid;

@RestController
public class UrlShortnerController {

    private final UrlShortnerService urlShortnerService;
    private final ClickEventProducer clickEventProducer;

    public UrlShortnerController(UrlShortnerService urlShortnerService, ClickEventProducer clickEventProducer) {
        this.urlShortnerService = urlShortnerService;
        this.clickEventProducer = clickEventProducer;
    }

    @PostMapping("/shortUrl")
    public ResponseEntity<ShortenUrlResponse> shorten( @Valid @RequestBody ShortenUrlRequest request) {
        ShortenUrlResponse response = urlShortnerService.shorten(request);

        return ResponseEntity.status(HttpStatus.CREATED).body(response);
    }

    @GetMapping("/{shortCode:[A-Za-z0-9]+}")
    public ResponseEntity<Void> redirect(@PathVariable String shortCode) {

        String originalUrl = urlShortnerService.resolve(shortCode);
        System.out.println("Short Code: " + shortCode);
        System.out.println("Original URL: " + originalUrl);
         if (originalUrl == null || originalUrl.isBlank()) {
        throw new ResponseStatusException(
                HttpStatus.INTERNAL_SERVER_ERROR,
                "Stored original URL is missing"
        );
    }
        clickEventProducer.publishEvent(shortCode);

        return ResponseEntity.status(HttpStatus.FOUND).location(URI.create(originalUrl)).build();
    }

}
