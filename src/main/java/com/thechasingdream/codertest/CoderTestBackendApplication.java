package com.thechasingdream.codertest;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.scheduling.annotation.EnableScheduling;

@SpringBootApplication
@EnableScheduling
public class CoderTestBackendApplication {

    public static void main(String[] args) {
        SpringApplication.run(CoderTestBackendApplication.class, args);
    }

}
