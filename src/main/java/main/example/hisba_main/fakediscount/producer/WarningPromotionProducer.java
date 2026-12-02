package main.example.hisba_main.fakediscount.producer;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import main.example.hisba_main.common.exception.ServiceUnavailableException;
import main.example.hisba_main.fakediscount.config.WarningPromotionTopicProperties;
import main.example.hisba_main.fakediscount.dto.WarningPromotionMessage;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.kafka.support.SendResult;
import org.springframework.stereotype.Component;
import tools.jackson.databind.json.JsonMapper;

import java.util.concurrent.ExecutionException;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;

@Slf4j
@Component
@RequiredArgsConstructor
public class WarningPromotionProducer {

    private final KafkaTemplate<String, String> kafkaTemplate;
    private final JsonMapper jsonMapper;
    private final WarningPromotionTopicProperties properties;

    public String send(WarningPromotionMessage message) {
        String key = message.fakeDiscount().id().toString();
        String value = jsonMapper.writeValueAsString(message);
        try {
            SendResult<String, String> result = kafkaTemplate.send(properties.topic(), key, value)
                    .get(properties.sendTimeout().toMillis(), TimeUnit.MILLISECONDS);
            log.info("Warning promotion published: messageId={}, fakeDiscountId={}, topic={}, partition={}, offset={}",
                    message.messageId(), key, properties.topic(), result.getRecordMetadata().partition(),
                    result.getRecordMetadata().offset());
            return properties.topic();
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw unavailable(message, e);
        } catch (ExecutionException | TimeoutException e) {
            throw unavailable(message, e);
        }
    }

    private ServiceUnavailableException unavailable(WarningPromotionMessage message, Exception e) {
        log.error("Failed to publish warning promotion: messageId={}, fakeDiscountId={}, topic={}",
                message.messageId(), message.fakeDiscount().id(), properties.topic(), e);
        return new ServiceUnavailableException("Could not send the warning, try again later", e);
    }
}
