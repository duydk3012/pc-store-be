package com.datn.pc_store.modules.mining.config;

import lombok.Getter;
import lombok.Setter;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;

@Getter
@Setter
@Component
@ConfigurationProperties(prefix = "app.mining")
public class MiningProperties {
    private boolean scheduleEnabled = true;
    private String cron = "0 0 2 * * *";
    private long demoSeedMaxOrderId = 35002L;
    private long demoSeedMaxReviewId = 30200L;
    private long minClusterPriceVnd = 50000L;
    private int minRealOrders = 50;
    private int minRealCustomers = 20;
}
