package com.example.leaveflow;

import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;

@SpringBootTest(properties = "spring.datasource.url=jdbc:h2:mem:leaveflow")
class LeaveShiftManagerApplicationTests {

	@Test
	void contextLoads() {
	}

}
