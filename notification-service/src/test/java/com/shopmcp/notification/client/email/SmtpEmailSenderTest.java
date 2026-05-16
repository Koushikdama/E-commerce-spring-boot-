package com.shopmcp.notification.client.email;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import com.shopmcp.notification.config.EmailProperties;
import com.shopmcp.notification.entity.EmailStatus;
import jakarta.mail.Address;
import jakarta.mail.Message;
import jakarta.mail.MessagingException;
import jakarta.mail.Session;
import jakarta.mail.internet.InternetAddress;
import jakarta.mail.internet.MimeMessage;
import java.io.IOException;
import java.time.Duration;
import java.util.Properties;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.mail.MailAuthenticationException;
import org.springframework.mail.MailSendException;
import org.springframework.mail.javamail.JavaMailSender;

class SmtpEmailSenderTest {

    private static final EmailMessage MESSAGE = new EmailMessage("ShopMCP <no-reply@shopmcp.dev>",
            "asha@example.com", "[ShopMCP] Order confirmed", "Hi Asha,\n\nYour order is confirmed.");

    private final JavaMailSender mailSender = mock(JavaMailSender.class);
    private final SmtpEmailSender sender = new SmtpEmailSender(mailSender,
            new EmailProperties("smtp", "ShopMCP <no-reply@shopmcp.dev>", 200, Duration.ofMillis(300)));

    @BeforeEach
    void setUp() {
        when(mailSender.createMimeMessage())
                .thenAnswer(invocation -> new MimeMessage(Session.getInstance(new Properties())));
    }

    @Test
    void sendsAPlainTextMessageWithSenderNameRecipientAndSubject() throws MessagingException, IOException {
        ArgumentCaptor<MimeMessage> sent = ArgumentCaptor.forClass(MimeMessage.class);

        EmailSendResult result = sender.send(MESSAGE).block();

        verify(mailSender).send(sent.capture());
        InternetAddress from = (InternetAddress) sent.getValue().getFrom()[0];
        Address[] to = sent.getValue().getRecipients(Message.RecipientType.TO);
        assertThat(result.status()).isEqualTo(EmailStatus.SENT);
        assertThat(from.getPersonal()).isEqualTo("ShopMCP");
        assertThat(from.getAddress()).isEqualTo("no-reply@shopmcp.dev");
        assertThat(to).extracting(Address::toString).containsExactly("asha@example.com");
        assertThat(sent.getValue().getSubject()).isEqualTo("[ShopMCP] Order confirmed");
        assertThat(sent.getValue().getContent()).isEqualTo(MESSAGE.body());
    }

    @Test
    void failuresBecomeAFailedResultWithAReasonAndNoDetails() {
        doThrow(new MailAuthenticationException("535 bad credentials for secret-user"))
                .when(mailSender).send(any(MimeMessage.class));
        EmailSendResult rejected = sender.send(MESSAGE).block();
        doThrow(new MailSendException("connection refused")).when(mailSender).send(any(MimeMessage.class));
        EmailSendResult unreachable = sender.send(MESSAGE).block();

        assertThat(rejected).isEqualTo(EmailSendResult.failed(SmtpEmailSender.AUTHENTICATION_FAILED));
        assertThat(unreachable).isEqualTo(EmailSendResult.failed(SmtpEmailSender.SEND_FAILED));
    }

    @Test
    void aSlowServerTimesOut() {
        doAnswer(invocation -> {
            Thread.sleep(2_000);
            return null;
        }).when(mailSender).send(any(MimeMessage.class));

        assertThat(sender.send(MESSAGE).block()).isEqualTo(EmailSendResult.failed(SmtpEmailSender.TIMED_OUT));
    }

    @Test
    void aMissingOrBrokenAddressIsNotSent() {
        EmailSendResult missing = sender.send(new EmailMessage(MESSAGE.from(), " ", "s", "b")).block();
        EmailSendResult broken = sender.send(new EmailMessage(MESSAGE.from(), "not an address", "s", "b")).block();

        assertThat(missing).isEqualTo(EmailSendResult.failed(MockEmailSender.MISSING_ADDRESS));
        assertThat(broken).isEqualTo(EmailSendResult.failed(SmtpEmailSender.INVALID_MESSAGE));
        verify(mailSender, org.mockito.Mockito.never()).send(any(MimeMessage.class));
    }
}
