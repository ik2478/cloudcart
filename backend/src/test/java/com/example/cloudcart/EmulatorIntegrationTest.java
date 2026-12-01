package com.example.cloudcart;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;

import com.example.cloudcart.dto.ProductRequest;
import com.example.cloudcart.model.Product;
import com.example.cloudcart.service.ImageStorage;
import com.example.cloudcart.service.NotFoundException;
import com.example.cloudcart.service.ProductService;

/**
 * Runs the real DynamoDB and S3 code paths against the AWS Emulator. Skipped unless
 * AWS_ENDPOINT_URL is set (scripts/test-backend.sh sets it). Uses its own table and bucket so
 * it does not touch the app's catalog.
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.NONE, properties = {
        "cloudcart.aws.table-name=cloudcart-products-it",
        "cloudcart.aws.bucket-name=cloudcart-images-it",
        "cloudcart.seed=false"})
@EnabledIfEnvironmentVariable(named = "AWS_ENDPOINT_URL", matches = ".+")
class EmulatorIntegrationTest {

    @Autowired
    ProductService service;

    @Test
    void productAndImageRoundTrip() {
        // DynamoDB PutItem + GetItem
        Product created = service.create(new ProductRequest("Test Lamp", "A lamp", "Home",
                new BigDecimal("12.34"), 3));
        Product loaded = service.get(created.getId());
        assertThat(loaded.getName()).isEqualTo("Test Lamp");
        assertThat(loaded.getPrice()).isEqualByComparingTo("12.34");
        assertThat(loaded.getStock()).isEqualTo(3);

        // DynamoDB Scan with a filter applied in the service
        assertThat(service.list("home")).extracting(Product::getId).contains(created.getId());
        assertThat(service.list("Audio")).extracting(Product::getId).doesNotContain(created.getId());

        // Update
        Product updated = service.update(created.getId(), new ProductRequest("Test Lamp 2", null, "Home",
                new BigDecimal("9.99"), 0));
        assertThat(service.get(updated.getId()).getName()).isEqualTo("Test Lamp 2");

        // S3 PutObject + GetObject, content type preserved
        byte[] png = {(byte) 0x89, 'P', 'N', 'G', 1, 2, 3};
        service.attachImage(created.getId(), png, "image/png");
        ImageStorage.StoredImage img = service.image(created.getId());
        assertThat(img.bytes()).isEqualTo(png);
        assertThat(img.contentType()).isEqualTo("image/png");

        // Replacing the image deletes the old object
        String oldKey = service.get(created.getId()).getImageKey();
        byte[] svg = "<svg xmlns='http://www.w3.org/2000/svg'/>".getBytes(StandardCharsets.UTF_8);
        service.attachImage(created.getId(), svg, "image/svg+xml");
        assertThat(service.get(created.getId()).getImageKey()).isNotEqualTo(oldKey);
        assertThat(service.image(created.getId()).bytes()).isEqualTo(svg);

        // Unsupported type is rejected before anything is written
        assertThatThrownBy(() -> service.attachImage(created.getId(), png, "text/html"))
                .isInstanceOf(IllegalArgumentException.class);

        // DeleteItem + DeleteObject
        service.delete(created.getId());
        assertThatThrownBy(() -> service.get(created.getId())).isInstanceOf(NotFoundException.class);
    }
}
