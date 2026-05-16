package com.shopmcp.notification.client.email;

import com.shopmcp.notification.config.EmailProperties;
import jakarta.mail.MessagingException;
import jakarta.mail.internet.MimeMessage;
import java.nio.charset.StandardCharsets;
import java.util.concurrent.TimeoutException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.mail.MailAuthenticationException;
import org.springframework.mail.MailException;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.mail.javamail.MimeMessageHelper;
import org.springframework.stereotype.Component;
import reactor.core.publisher.Mono;
import reactor.core.scheduler.Schedulers;

@Component
@ConditionalOnProperty(prefix = "shopmcp.email", name = "sender", havingValue = "smtp")
public class SmtpEmailSender implements EmailSender {

    public static final String AUTHENTICATION_FAILED = "SMTP_AUTHENTICATION_FAILED";
    public static final String SEND_FAILED = "SMTP_SEND_FAILED";
    public static final String TIMED_OUT = "SMTP_TIMEOUT";
    public static final String INVALID_MESSAGE = "EMAIL_INVALID";
    private static final Logger log = LoggerFactory.getLogger(SmtpEmailSender.class);

    private final JavaMailSender mailSender;
    private final EmailProperties properties;

    public SmtpEmailSender(JavaMailSender mailSender, EmailProperties properties) {
        this.mailSender = mailSender;
        this.properties = properties;
    }

    @Override
    public Mono<EmailSendResult> send(EmailMessage message) {
        if (message.to() == null || message.to().isBlank()) {
            return Mono.just(EmailSendResult.failed(MockEmailSender.MISSING_ADDRESS));
        }
        return Mono.fromCallable(() -> deliver(message))
                .subscribeOn(Schedulers.boundedElastic())
                .timeout(properties.sendTimeout())
                .onErrorResume(error -> Mono.just(failed(message, error)));
    }

    private EmailSendResult deliver(EmailMessage message) throws MessagingException {
        MimeMessage mime = mailSender.createMimeMessage();
        MimeMessageHelper helper = new MimeMessageHelper(mime, false, StandardCharsets.UTF_8.name());
        helper.setFrom(message.from());
        helper.setTo(message.to());
        helper.setSubject(message.subject());
        helper.setText(message.body(), false);
        mailSender.send(mime);
        log.atInfo().setMessage("Email sent")
                .addKeyValue("to", EmailMasker.mask(message.to()))
                .addKeyValue("subject", message.subject())
                .log();
        return EmailSendResult.sent();
    }

    private static EmailSendResult failed(EmailMessage message, Throwable error) {
        String reason = switch (error) {
            case MailAuthenticationException authentication -> AUTHENTICATION_FAILED;
            case MailException mail -> SEND_FAILED;
            case TimeoutException timeout -> TIMED_OUT;
            case MessagingException invalid -> INVALID_MESSAGE;
            default -> SEND_FAILED;
        };
        log.atWarn().setMessage("Email not sent")
                .addKeyValue("to", EmailMasker.mask(message.to()))
                .addKeyValue("reason", reason)
                .addKeyValue("error", error.getClass().getSimpleName())
                .log();
        return EmailSendResult.failed(reason);
    }
}
