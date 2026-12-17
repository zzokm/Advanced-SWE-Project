package com.paylink;

import com.paylink.preview.PreviewProperties;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.context.properties.EnableConfigurationProperties;

@SpringBootApplication
@EnableConfigurationProperties(PreviewProperties.class)
public class PayLinkApplication {

    public static void main(String[] args) {
        SpringApplication.run(PayLinkApplication.class, args);
    }
}
