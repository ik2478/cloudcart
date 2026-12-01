package com.example.cloudcart.repository;

import java.util.Comparator;
import java.util.List;
import java.util.Optional;

import org.springframework.stereotype.Repository;

import com.example.cloudcart.config.AwsProperties;
import com.example.cloudcart.model.Product;

import software.amazon.awssdk.enhanced.dynamodb.DynamoDbEnhancedClient;
import software.amazon.awssdk.enhanced.dynamodb.DynamoDbTable;
import software.amazon.awssdk.enhanced.dynamodb.Key;
import software.amazon.awssdk.enhanced.dynamodb.TableSchema;

@Repository
public class ProductRepository {

    private final DynamoDbTable<Product> table;

    public ProductRepository(DynamoDbEnhancedClient enhanced, AwsProperties props) {
        this.table = enhanced.table(props.tableName(), TableSchema.fromBean(Product.class));
    }

    public DynamoDbTable<Product> table() {
        return table;
    }

    /** Full table scan: fine for a demo catalog, not for a large one. */
    public List<Product> findAll() {
        return table.scan().items().stream()
                .sorted(Comparator.comparing(Product::getCreatedAt, Comparator.nullsLast(Comparator.naturalOrder())))
                .toList();
    }

    public Optional<Product> findById(String id) {
        return Optional.ofNullable(table.getItem(Key.builder().partitionValue(id).build()));
    }

    public Product save(Product product) {
        table.putItem(product);
        return product;
    }

    public void deleteById(String id) {
        table.deleteItem(Key.builder().partitionValue(id).build());
    }

    public boolean isEmpty() {
        return table.scan(r -> r.limit(1)).items().stream().findAny().isEmpty();
    }
}
