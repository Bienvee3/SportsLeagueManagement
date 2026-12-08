package com.league.sportsleague;

import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.ContextConfiguration;

@SpringBootTest
@ActiveProfiles("test")
@ContextConfiguration(initializers = com.league.sportsleague.PostgresContainerInitializer.class)
class SportsLeagueManagementApplicationTests {

	@Test
	void contextLoads() {
	}

}
