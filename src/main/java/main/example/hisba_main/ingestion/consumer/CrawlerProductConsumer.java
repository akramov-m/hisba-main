package main.example.hisba_main.ingestion.consumer;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import main.example.hisba_main.ingestion.dto.CrawlerProductMessage;
import main.example.hisba_main.ingestion.service.CrawlerProductIngestionService;
import org.apache.kafka.clients.consumer.ConsumerRecord;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.stereotype.Component;
import tools.jackson.databind.json.JsonMapper;

@Slf4j
@Component
@RequiredArgsConstructor
public class CrawlerProductConsumer {

    private final JsonMapper jsonMapper;
    private final CrawlerProductIngestionService ingestionService;

    @KafkaListener(topics = "${hisba.kafka.topics.crawler-products}")
    public void consume(ConsumerRecord<String, String> record) {
        log.debug("Received crawler product: topic={}, partition={}, offset={}, key={}",
                record.topic(), record.partition(), record.offset(), record.key());

        CrawlerProductMessage message = jsonMapper.readValue(record.value(), CrawlerProductMessage.class);
        ingestionService.ingest(message);
    }
}
