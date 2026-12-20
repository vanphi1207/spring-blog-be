package me.ihqqq.spring_blog;

import org.junit.jupiter.api.Disabled;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;

@Disabled("Requires a running MySQL and DB_* environment variables")
@SpringBootTest
class SpringBlogApplicationTests {

	@Test
	void contextLoads() {
	}

}