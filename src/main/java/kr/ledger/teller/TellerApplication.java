package kr.ledger.teller;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.context.properties.ConfigurationPropertiesScan;

@SpringBootApplication
@ConfigurationPropertiesScan
public class TellerApplication {

	public static void main(String[] args) {
		SpringApplication.run(TellerApplication.class, args);
	}

}
