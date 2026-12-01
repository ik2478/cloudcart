package com.example.cloudcart.config;

import java.io.InputStream;
import java.net.URI;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.KeyStore;
import java.security.cert.Certificate;
import java.security.cert.CertificateFactory;
import java.util.Collection;

import javax.net.ssl.TrustManagerFactory;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import software.amazon.awssdk.auth.credentials.DefaultCredentialsProvider;
import software.amazon.awssdk.enhanced.dynamodb.DynamoDbEnhancedClient;
import software.amazon.awssdk.http.SdkHttpClient;
import software.amazon.awssdk.http.apache5.Apache5HttpClient;
import software.amazon.awssdk.regions.Region;
import software.amazon.awssdk.services.dynamodb.DynamoDbClient;
import software.amazon.awssdk.services.dynamodb.DynamoDbClientBuilder;
import software.amazon.awssdk.services.s3.S3Client;
import software.amazon.awssdk.services.s3.S3ClientBuilder;

/**
 * Builds the AWS SDK clients. When an endpoint is configured (the AWS Emulator), the clients
 * point at it and trust only the emulator's per-run CA certificate for those connections; the
 * JVM's default trust store is left untouched.
 */
@Configuration
public class AwsConfig {

    private static final Logger log = LoggerFactory.getLogger(AwsConfig.class);

    private final AwsProperties props;

    public AwsConfig(AwsProperties props) {
        this.props = props;
        if (!props.hasEndpoint() && !props.allowRealAws()) {
            throw new IllegalStateException(
                    "No AWS endpoint configured (AWS_ENDPOINT_URL). CloudCart is meant to run against the "
                            + "AWS Emulator: start it with scripts/run-backend.sh, or set "
                            + "cloudcart.aws.allow-real-aws=true to use real AWS on purpose.");
        }
        log.info("AWS endpoint: {} (region {})",
                props.hasEndpoint() ? props.endpoint() : "real AWS", props.region());
    }

    @Bean(destroyMethod = "close")
    public SdkHttpClient awsHttpClient() throws Exception {
        Apache5HttpClient.Builder builder = Apache5HttpClient.builder();
        if (props.hasCaBundle()) {
            TrustManagerFactory tmf = trustManagersFor(Path.of(props.caBundle()));
            builder.tlsTrustManagersProvider(tmf::getTrustManagers);
        }
        return builder.build();
    }

    @Bean(destroyMethod = "close")
    public DynamoDbClient dynamoDbClient(SdkHttpClient http) {
        DynamoDbClientBuilder b = DynamoDbClient.builder()
                .httpClient(http)
                .region(Region.of(props.region()))
                .credentialsProvider(DefaultCredentialsProvider.builder().build());
        if (props.hasEndpoint()) {
            b.endpointOverride(URI.create(props.endpoint()));
        }
        return b.build();
    }

    @Bean
    public DynamoDbEnhancedClient dynamoDbEnhancedClient(DynamoDbClient client) {
        return DynamoDbEnhancedClient.builder().dynamoDbClient(client).build();
    }

    @Bean(destroyMethod = "close")
    public S3Client s3Client(SdkHttpClient http) {
        S3ClientBuilder b = S3Client.builder()
                .httpClient(http)
                .region(Region.of(props.region()))
                .credentialsProvider(DefaultCredentialsProvider.builder().build());
        if (props.hasEndpoint()) {
            // bucket.127.0.0.1 is not resolvable, so address buckets in the path instead.
            b.endpointOverride(URI.create(props.endpoint())).forcePathStyle(true);
        }
        return b.build();
    }

    private static TrustManagerFactory trustManagersFor(Path pem) throws Exception {
        KeyStore ks = KeyStore.getInstance(KeyStore.getDefaultType());
        ks.load(null, null);
        try (InputStream in = Files.newInputStream(pem)) {
            Collection<? extends Certificate> certs =
                    CertificateFactory.getInstance("X.509").generateCertificates(in);
            int i = 0;
            for (Certificate c : certs) {
                ks.setCertificateEntry("aws-emulator-" + i++, c);
            }
        }
        TrustManagerFactory tmf = TrustManagerFactory.getInstance(TrustManagerFactory.getDefaultAlgorithm());
        tmf.init(ks);
        return tmf;
    }
}
