package main.example.hisba_main;

import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;

@SpringBootTest(properties = {"hisba.fake-discount.backfill-on-startup=false", "hisba.fake-discount.scan.enabled=false"})
class HisbaMainApplicationTests {

	@Test
	void contextLoads() {
	}

}
