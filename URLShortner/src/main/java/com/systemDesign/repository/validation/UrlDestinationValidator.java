
package com.systemDesign.repository.validation;

import java.net.URI;
import java.net.URISyntaxException;
import java.util.Locale;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ResponseStatusException;

@Component
public class UrlDestinationValidator {

    public URI validate(String originalUrl) {

        if (originalUrl == null ||
                originalUrl.isBlank() ||
                originalUrl.length() > 2048 ||
                !originalUrl.equals(originalUrl.strip())) {

            throw badRequest("Invalid URL");
        }

        try {
            URI uri = new URI(originalUrl);

            String scheme = uri.getScheme();

            if (scheme == null ||
                !(scheme.equalsIgnoreCase("http") ||
                  scheme.equalsIgnoreCase("https"))) {

                throw badRequest(
                    "Only HTTP and HTTPS URLs are allowed"
                );
            }

            if (uri.isOpaque() ||
                uri.getHost() == null ||
                uri.getHost().isBlank()) {

                throw badRequest(
                    "URL must contain a valid hostname"
                );
            }

            // Reject embedded credentials
            if (uri.getRawUserInfo() != null) {
                throw badRequest(
                    "Credentials in URLs are not allowed"
                );
            }

            String host = uri.getHost()
                    .toLowerCase(Locale.ROOT);

            // Basic public-service restriction
            if (host.equals("localhost") ||
                host.endsWith(".localhost") ||
                host.equals("127.0.0.1") ||
                host.equals("[::1]")) {

                throw badRequest(
                    "Localhost destinations are not allowed"
                );
            }

            return uri;

        } catch (URISyntaxException ex) {
            throw badRequest("Invalid URL format");
        }
    }

    private ResponseStatusException badRequest(
            String message) {

        return new ResponseStatusException(
            HttpStatus.BAD_REQUEST,
            message
        );
    }
}
