package com.attendance;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

@SpringBootApplication
public class AttendanceSystemApplication {

    public static void main(String[] args) {
        if ("true".equals(System.getenv("ATTENDIQ_COPY"))) DatabaseTransfer.run();
        SpringApplication.run(AttendanceSystemApplication.class, args);
    }

}