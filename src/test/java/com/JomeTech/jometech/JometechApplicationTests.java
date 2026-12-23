package com.JomeTech.jometech;

import org.junit.jupiter.api.Disabled;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;

@SpringBootTest
@Disabled("Requires live PostgreSQL instance and environment secrets; unit/flow tests run in MoneyFlowAndSecurityTests")
class JometechApplicationTests {

	@Test
	void contextLoads() {
	}

}
