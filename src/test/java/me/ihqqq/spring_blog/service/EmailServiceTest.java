package me.ihqqq.spring_blog.service;

import jakarta.mail.Multipart;
import jakarta.mail.Part;
import jakarta.mail.Session;
import jakarta.mail.internet.MimeMessage;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.test.util.ReflectionTestUtils;

import java.util.Properties;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class EmailServiceTest {

    private static final String MALICIOUS_NAME = "<a href=\"http://evil.test\">Nhận quà</a>";

    @Mock JavaMailSender mailSender;

    @InjectMocks EmailService emailService;

    private MimeMessage message;

    @BeforeEach
    void setUp() {
        ReflectionTestUtils.setField(emailService, "fromEmail", "no-reply@spring-blog.test");
        ReflectionTestUtils.setField(emailService, "baseUrl", "http://localhost:8080");
        ReflectionTestUtils.setField(emailService, "frontendUrl", "http://localhost:5173");

        message = new MimeMessage(Session.getInstance(new Properties()));
        when(mailSender.createMimeMessage()).thenReturn(message);
    }

    // Email dạng multipart lồng nhau, đi vào trong đến khi gặp phần nội dung HTML
    private static String htmlOf(Part part) throws Exception {
        Object content = part.getContent();
        if (content instanceof Multipart multipart) {
            StringBuilder html = new StringBuilder();
            for (int i = 0; i < multipart.getCount(); i++) {
                html.append(htmlOf(multipart.getBodyPart(i)));
            }
            return html.toString();
        }
        return content.toString();
    }

    private void assertUsernameIsEscaped() throws Exception {
        verify(mailSender).send(message);
        assertThat(htmlOf(message))
                .contains("&lt;a href=")
                .doesNotContain("<a href=\"http://evil.test\">");
    }

    @Test
    void verificationEmailEscapesUsername() throws Exception {
        emailService.sendVerificationEmail("victim@example.com", MALICIOUS_NAME, "token");

        assertUsernameIsEscaped();
    }

    @Test
    void passwordResetEmailEscapesUsername() throws Exception {
        emailService.sendPasswordResetEmail("victim@example.com", MALICIOUS_NAME, "token");

        assertUsernameIsEscaped();
    }

    @Test
    void passwordChangedEmailEscapesUsername() throws Exception {
        emailService.sendPasswordChangedEmail("victim@example.com", MALICIOUS_NAME);

        assertUsernameIsEscaped();
    }
}