package com.example.cloudcart;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.context.properties.ConfigurationPropertiesScan;

@SpringBootApplication
@ConfigurationPropertiesScan
public class CloudCartApplication {
    public static void main(String[] args) {
        SpringApplication.run(CloudCartApplication.class, args);
    }
}
