package com.muster.mieterstrom;

import com.muster.mieterstrom.shared.BillingProperties;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.context.properties.ConfigurationPropertiesScan;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.scheduling.annotation.EnableScheduling;

@SpringBootApplication
@EnableScheduling
@ConfigurationPropertiesScan
@EnableConfigurationProperties(BillingProperties.class)
public class MieterstromApplication {

    public static void main(String[] args) {
        SpringApplication.run(MieterstromApplication.class, args);
    }
}
