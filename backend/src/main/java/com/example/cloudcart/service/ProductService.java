package com.example.cloudcart.service;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

import org.springframework.stereotype.Service;

import com.example.cloudcart.dto.ProductRequest;
import com.example.cloudcart.model.Product;
import com.example.cloudcart.repository.ProductRepository;

@Service
public class ProductService {

    private final ProductRepository repository;
    private final ImageStorage images;

    public ProductService(ProductRepository repository, ImageStorage images) {
        this.repository = repository;
        this.images = images;
    }

    public List<Product> list(String category) {
        List<Product> all = repository.findAll();
        if (category == null || category.isBlank()) {
            return all;
        }
        return all.stream().filter(p -> category.equalsIgnoreCase(p.getCategory())).toList();
    }

    public Product get(String id) {
        return repository.findById(id).orElseThrow(() -> new NotFoundException("Product not found: " + id));
    }

    public Product create(ProductRequest req) {
        Product p = new Product();
        p.setId(UUID.randomUUID().toString());
        p.setCreatedAt(Instant.now().toString());
        apply(p, req);
        return repository.save(p);
    }

    public Product update(String id, ProductRequest req) {
        Product p = get(id);
        apply(p, req);
        return repository.save(p);
    }

    public void delete(String id) {
        Product p = get(id);
        if (p.getImageKey() != null) {
            images.delete(p.getImageKey());
        }
        repository.deleteById(id);
    }

    public Product attachImage(String id, byte[] bytes, String contentType) {
        if (contentType == null || !ImageStorage.ALLOWED_TYPES.contains(contentType)) {
            throw new IllegalArgumentException("Unsupported image type: " + contentType
                    + " (allowed: " + String.join(", ", ImageStorage.ALLOWED_TYPES) + ")");
        }
        if (bytes.length == 0) {
            throw new IllegalArgumentException("Image file is empty");
        }
        Product p = get(id);
        String oldKey = p.getImageKey();
        String key = "products/" + id + "/" + UUID.randomUUID() + "." + ImageStorage.extensionFor(contentType);
        images.put(key, bytes, contentType);
        p.setImageKey(key);
        p.setImageContentType(contentType);
        repository.save(p);
        if (oldKey != null) {
            images.delete(oldKey);
        }
        return p;
    }

    public ImageStorage.StoredImage image(String id) {
        Product p = get(id);
        if (p.getImageKey() == null) {
            throw new NotFoundException("Product has no image: " + id);
        }
        return images.get(p.getImageKey());
    }

    private static void apply(Product p, ProductRequest req) {
        p.setName(req.name().trim());
        p.setDescription(req.description() == null ? null : req.description().trim());
        p.setCategory(req.category().trim());
        p.setPrice(req.price());
        p.setStock(req.stock());
    }
}
