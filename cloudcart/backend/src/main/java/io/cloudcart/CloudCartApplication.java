package io.cloudcart;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.context.properties.ConfigurationPropertiesScan;
import org.springframework.scheduling.annotation.EnableScheduling;

/**
 * CloudCart: the transactional workload used to exercise release behaviour (report §5.2, objective O1).
 */
@SpringBootApplication
@ConfigurationPropertiesScan
@EnableScheduling
public class CloudCartApplication {
    public static void main(String[] args) {
        SpringApplication.run(CloudCartApplication.class, args);
    }
}
