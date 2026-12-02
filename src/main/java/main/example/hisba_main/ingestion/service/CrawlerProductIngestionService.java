package main.example.hisba_main.ingestion.service;

import main.example.hisba_main.ingestion.dto.CrawlerProductMessage;

public interface CrawlerProductIngestionService {

    void ingest(CrawlerProductMessage message);
}
