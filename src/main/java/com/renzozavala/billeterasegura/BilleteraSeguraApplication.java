package com.renzozavala.billeterasegura;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.scheduling.annotation.EnableScheduling;

@SpringBootApplication
@EnableScheduling
public class BilleteraSeguraApplication {

    public static void main(String[] args) {
        SpringApplication.run(BilleteraSeguraApplication.class, args);
    }
}
