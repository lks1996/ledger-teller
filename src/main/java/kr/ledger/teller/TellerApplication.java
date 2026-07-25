package kr.ledger.teller;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.context.properties.ConfigurationPropertiesScan;
import org.springframework.scheduling.annotation.EnableScheduling;

@SpringBootApplication
@ConfigurationPropertiesScan
@EnableScheduling   // 생성 스케줄 + 멈춘 주제 회수 잡
public class TellerApplication {

	public static void main(String[] args) {
		SpringApplication.run(TellerApplication.class, args);
	}

}
