package com.example.cloudcart.service;

import java.util.Set;

import org.springframework.stereotype.Service;

import com.example.cloudcart.config.AwsProperties;

import software.amazon.awssdk.core.ResponseBytes;
import software.amazon.awssdk.core.sync.RequestBody;
import software.amazon.awssdk.services.s3.S3Client;
import software.amazon.awssdk.services.s3.model.GetObjectResponse;
import software.amazon.awssdk.services.s3.model.NoSuchKeyException;

/** Product images in S3, one object per product under {@code products/<id>/}. */
@Service
public class ImageStorage {

    public static final Set<String> ALLOWED_TYPES =
            Set.of("image/png", "image/jpeg", "image/gif", "image/webp", "image/svg+xml");

    public record StoredImage(byte[] bytes, String contentType) {}

    private final S3Client s3;
    private final String bucket;

    public ImageStorage(S3Client s3, AwsProperties props) {
        this.s3 = s3;
        this.bucket = props.bucketName();
    }

    public void put(String key, byte[] bytes, String contentType) {
        s3.putObject(r -> r.bucket(bucket).key(key).contentType(contentType), RequestBody.fromBytes(bytes));
    }

    public StoredImage get(String key) {
        try {
            ResponseBytes<GetObjectResponse> obj = s3.getObjectAsBytes(r -> r.bucket(bucket).key(key));
            return new StoredImage(obj.asByteArray(), obj.response().contentType());
        } catch (NoSuchKeyException e) {
            throw new NotFoundException("Image not found: " + key);
        }
    }

    public void delete(String key) {
        s3.deleteObject(r -> r.bucket(bucket).key(key));
    }

    public static String extensionFor(String contentType) {
        return switch (contentType) {
            case "image/png" -> "png";
            case "image/jpeg" -> "jpg";
            case "image/gif" -> "gif";
            case "image/webp" -> "webp";
            case "image/svg+xml" -> "svg";
            default -> "bin";
        };
    }
}
