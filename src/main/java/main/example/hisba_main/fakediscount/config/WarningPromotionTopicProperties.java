package main.example.hisba_main.fakediscount.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

import java.time.Duration;

@ConfigurationProperties("hisba.kafka.warning-promotion")
public record WarningPromotionTopicProperties(
        String topic,
        int partitions,
        short replicas,
        Duration sendTimeout
) {
}
