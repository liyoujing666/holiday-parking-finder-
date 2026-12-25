package com.gusu.parking;

import org.mybatis.spring.annotation.MapperScan;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.context.properties.ConfigurationPropertiesScan;
import org.springframework.boot.autoconfigure.security.servlet.UserDetailsServiceAutoConfiguration;

@SpringBootApplication(exclude = UserDetailsServiceAutoConfiguration.class)
@MapperScan("com.gusu.parking.mapper")
@ConfigurationPropertiesScan
public class HolidayParkingApplication {

    public static void main(String[] args) {
        SpringApplication.run(HolidayParkingApplication.class, args);
    }
}
