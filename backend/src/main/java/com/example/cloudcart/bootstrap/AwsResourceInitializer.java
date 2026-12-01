package com.example.cloudcart.bootstrap;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.InitializingBean;
import org.springframework.stereotype.Component;

import com.example.cloudcart.config.AwsProperties;

import software.amazon.awssdk.services.dynamodb.DynamoDbClient;
import software.amazon.awssdk.services.dynamodb.model.AttributeDefinition;
import software.amazon.awssdk.services.dynamodb.model.BillingMode;
import software.amazon.awssdk.services.dynamodb.model.KeySchemaElement;
import software.amazon.awssdk.services.dynamodb.model.KeyType;
import software.amazon.awssdk.services.dynamodb.model.ResourceNotFoundException;
import software.amazon.awssdk.services.dynamodb.model.ScalarAttributeType;
import software.amazon.awssdk.services.s3.S3Client;
import software.amazon.awssdk.services.s3.model.NoSuchBucketException;

/**
 * Creates the DynamoDB table and S3 bucket if they are missing. The emulator keeps state in
 * memory only, so after every emulator restart they need to be created again.
 *
 * <p>Runs while the context starts, before the web server accepts requests, so no request can
 * arrive before the table and bucket exist.
 */
@Component
public class AwsResourceInitializer implements InitializingBean {

    private static final Logger log = LoggerFactory.getLogger(AwsResourceInitializer.class);

    private final DynamoDbClient dynamo;
    private final S3Client s3;
    private final AwsProperties props;

    public AwsResourceInitializer(DynamoDbClient dynamo, S3Client s3, AwsProperties props) {
        this.dynamo = dynamo;
        this.s3 = s3;
        this.props = props;
    }

    @Override
    public void afterPropertiesSet() {
        ensureTable();
        ensureBucket();
    }

    private void ensureTable() {
        String name = props.tableName();
        try {
            dynamo.describeTable(r -> r.tableName(name));
            log.info("DynamoDB table {} exists", name);
            return;
        } catch (ResourceNotFoundException e) {
            log.info("Creating DynamoDB table {}", name);
        }
        dynamo.createTable(r -> r.tableName(name)
                .billingMode(BillingMode.PAY_PER_REQUEST)
                .attributeDefinitions(AttributeDefinition.builder()
                        .attributeName("id").attributeType(ScalarAttributeType.S).build())
                .keySchema(KeySchemaElement.builder().attributeName("id").keyType(KeyType.HASH).build()));
        // As on AWS, a new table is CREATING until it becomes ACTIVE.
        dynamo.waiter().waitUntilTableExists(r -> r.tableName(name));
        log.info("DynamoDB table {} is ACTIVE", name);
    }

    private void ensureBucket() {
        String bucket = props.bucketName();
        try {
            s3.headBucket(r -> r.bucket(bucket));
            log.info("S3 bucket {} exists", bucket);
        } catch (NoSuchBucketException e) {
            log.info("Creating S3 bucket {}", bucket);
            s3.createBucket(r -> r.bucket(bucket));
            s3.waiter().waitUntilBucketExists(r -> r.bucket(bucket));
        }
    }
}
