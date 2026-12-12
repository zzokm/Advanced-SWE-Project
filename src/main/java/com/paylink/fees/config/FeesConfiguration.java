package com.paylink.fees.config;

import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.PropertySource;

@Configuration
@PropertySource("classpath:paylink-fees.properties")
@EnableConfigurationProperties(FeeProperties.class)
public class FeesConfiguration {}
