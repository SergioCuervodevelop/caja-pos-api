package com.sergiocuervo.cajapos;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.context.properties.ConfigurationPropertiesScan;

@SpringBootApplication
@ConfigurationPropertiesScan
public class CajaPosApplication {

    public static void main(String[] args) {
        SpringApplication.run(CajaPosApplication.class, args);
    }
}
