package com.example.cloudcart.config;

import java.net.URI;
import java.nio.file.Path;
import java.time.Duration;

import javax.net.ssl.TrustManagerFactory;

import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import io.micrometer.cloudwatch2.CloudWatchConfig;
import io.micrometer.cloudwatch2.CloudWatchMeterRegistry;
import io.micrometer.core.instrument.Clock;
import io.micrometer.core.instrument.config.MeterFilter;
import software.amazon.awssdk.auth.credentials.DefaultCredentialsProvider;
import software.amazon.awssdk.http.async.SdkAsyncHttpClient;
import software.amazon.awssdk.http.nio.netty.NettyNioAsyncHttpClient;
import software.amazon.awssdk.regions.Region;
import software.amazon.awssdk.services.cloudwatch.CloudWatchAsyncClient;
import software.amazon.awssdk.services.cloudwatch.CloudWatchAsyncClientBuilder;

/**
 * Publishes application metrics to CloudWatch with Micrometer. Every {@code cloudcart.metrics.step}
 * the registry sends the current values with PutMetricData. Like the DynamoDB and S3 clients, the
 * CloudWatch client points at the emulator and trusts only its CA.
 *
 * <p>Only CloudCart's own meters and HTTP request timings are sent; JVM, Tomcat and other built-in
 * meters are filtered out to keep the CloudWatch namespace readable.
 */
@Configuration
@ConditionalOnProperty(name = "cloudcart.metrics.enabled", havingValue = "true")
public class MetricsConfig {

    @Bean(destroyMethod = "close")
    public SdkAsyncHttpClient cloudWatchHttpClient(AwsProperties props) throws Exception {
        NettyNioAsyncHttpClient.Builder builder = NettyNioAsyncHttpClient.builder();
        if (props.hasCaBundle()) {
            TrustManagerFactory tmf = AwsConfig.trustManagersFor(Path.of(props.caBundle()));
            builder.tlsTrustManagersProvider(tmf::getTrustManagers);
        }
        return builder.build();
    }

    @Bean(destroyMethod = "close")
    public CloudWatchAsyncClient cloudWatchAsyncClient(AwsProperties props, SdkAsyncHttpClient http) {
        CloudWatchAsyncClientBuilder b = CloudWatchAsyncClient.builder()
                .httpClient(http)
                .region(Region.of(props.region()))
                .credentialsProvider(DefaultCredentialsProvider.builder().build());
        if (props.hasEndpoint()) {
            b.endpointOverride(URI.create(props.endpoint()));
        }
        return b.build();
    }

    /** Closed before the client it depends on, so the last batch is still sent on shutdown. */
    @Bean
    public CloudWatchMeterRegistry cloudWatchMeterRegistry(MetricsProperties metrics, CloudWatchAsyncClient client) {
        CloudWatchConfig config = new CloudWatchConfig() {
            @Override
            public String get(String key) {
                return null; // defaults for everything not overridden below
            }

            @Override
            public String namespace() {
                return metrics.namespace();
            }

            @Override
            public Duration step() {
                return metrics.step();
            }
        };
        CloudWatchMeterRegistry registry = new CloudWatchMeterRegistry(config, Clock.SYSTEM, client);
        registry.config().meterFilter(MeterFilter.denyUnless(id ->
                id.getName().startsWith("cloudcart.") || id.getName().equals("http.server.requests")));
        return registry;
    }
}
