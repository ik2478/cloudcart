package com.example.cloudcart.dto;

import java.math.BigDecimal;

import com.example.cloudcart.model.Product;

public record ProductResponse(
        String id,
        String name,
        String description,
        String category,
        BigDecimal price,
        Integer stock,
        String imageUrl,
        String createdAt) {

    public static ProductResponse from(Product p) {
        String imageUrl = p.getImageKey() == null ? null
                // Version the URL with the key so browsers refetch after a new upload.
                : "/api/products/" + p.getId() + "/image?v=" + Integer.toHexString(p.getImageKey().hashCode());
        return new ProductResponse(p.getId(), p.getName(), p.getDescription(), p.getCategory(),
                p.getPrice(), p.getStock(), imageUrl, p.getCreatedAt());
    }
}
