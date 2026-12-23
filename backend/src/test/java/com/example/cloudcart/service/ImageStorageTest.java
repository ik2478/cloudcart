package com.example.cloudcart.service;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

class ImageStorageTest {

    @ParameterizedTest
    @CsvSource({
            "image/png, png",
            "image/jpeg, jpg",
            "image/gif, gif",
            "image/webp, webp",
            "image/svg+xml, svg",
            "application/octet-stream, bin"
    })
    void extensionFor(String contentType, String extension) {
        assertThat(ImageStorage.extensionFor(contentType)).isEqualTo(extension);
    }

    @ParameterizedTest
    @CsvSource({"image/png", "image/jpeg", "image/gif", "image/webp", "image/svg+xml"})
    void everyAllowedTypeHasARealExtension(String contentType) {
        assertThat(ImageStorage.ALLOWED_TYPES).contains(contentType);
        assertThat(ImageStorage.extensionFor(contentType)).isNotEqualTo("bin");
    }
}
