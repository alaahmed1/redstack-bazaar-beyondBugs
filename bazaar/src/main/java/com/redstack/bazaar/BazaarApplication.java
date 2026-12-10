package com.redstack.bazaar;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

@SpringBootApplication
public class BazaarApplication {

	public static void main(String[] args) {
		// Without a read timeout the Oracle driver waits forever when the port
		// accepts the connection but the database never answers (e.g. a frozen
		// Docker VM), so startup hangs on "HikariPool-1 - Starting...".
		// A JVM property rather than a Hikari property: H2 tests reject unknown
		// connection settings. Override with -Doracle.jdbc.ReadTimeout=<ms>.
		if (System.getProperty("oracle.jdbc.ReadTimeout") == null) {
			System.setProperty("oracle.jdbc.ReadTimeout", "60000");
		}
		SpringApplication.run(BazaarApplication.class, args);
	}

}
