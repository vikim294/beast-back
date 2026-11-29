package com.vikim.beastback;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.context.properties.ConfigurationPropertiesScan;

@SpringBootApplication
@ConfigurationPropertiesScan

public class BeastBackApplication {

    public static void main(String[] args) {
        SpringApplication.run(BeastBackApplication.class, args);
    }

}
