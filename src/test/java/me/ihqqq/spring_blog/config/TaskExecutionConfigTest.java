package me.ihqqq.spring_blog.config;

import org.junit.jupiter.api.Test;
import org.springframework.boot.env.YamlPropertySourceLoader;
import org.springframework.core.env.PropertySource;
import org.springframework.core.io.ClassPathResource;

import java.io.IOException;

import static org.assertj.core.api.Assertions.assertThat;

class TaskExecutionConfigTest {

    @Test
    void asyncThreadPoolSettingsUseTheKeysSpringBootReads() throws IOException {
        PropertySource<?> yaml = new YamlPropertySourceLoader()
                .load("application", new ClassPathResource("application.yaml"))
                .getFirst();

        assertThat(yaml.getProperty("spring.task.execution.thread-name-prefix")).isEqualTo("email-async-");
        assertThat(yaml.getProperty("spring.task.execution.pool.core-size")).isEqualTo(2);
        assertThat(yaml.getProperty("spring.task.execution.pool.max-size")).isEqualTo(5);
        assertThat(yaml.getProperty("spring.task.execution.pool.queue-capacity")).isEqualTo(100);
    }
}