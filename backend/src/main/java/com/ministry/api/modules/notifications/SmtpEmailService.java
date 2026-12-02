package com.ministry.api.modules.notifications;

import com.ministry.api.config.AppProperties;
import jakarta.mail.MessagingException;
import jakarta.mail.internet.InternetAddress;
import jakarta.mail.internet.MimeMessage;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.mail.MailException;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.mail.javamail.MimeMessageHelper;
import org.springframework.stereotype.Service;
import org.thymeleaf.context.Context;
import org.thymeleaf.spring6.SpringTemplateEngine;
import org.springframework.core.io.ByteArrayResource;

import java.io.UnsupportedEncodingException;
import java.nio.charset.StandardCharsets;
import java.util.List;

@Service
public class SmtpEmailService {

    private static final Logger log = LoggerFactory.getLogger(SmtpEmailService.class);

    private final JavaMailSender mailSender;
    private final SpringTemplateEngine templateEngine;
    private final AppProperties.MailProperties mailProperties;

    public SmtpEmailService(
            JavaMailSender mailSender,
            SpringTemplateEngine templateEngine,
            AppProperties appProperties
    ) {
        this.mailSender = mailSender;
        this.templateEngine = templateEngine;
        this.mailProperties = appProperties.mail();
    }

    public void dispatchEmail(EmailMessage message, List<EmailAttachment> attachments) {
        try {
            MimeMessage mimeMessage = mailSender.createMimeMessage();
            MimeMessageHelper helper = new MimeMessageHelper(
                    mimeMessage,
                    MimeMessageHelper.MULTIPART_MODE_MIXED_RELATED,
                    StandardCharsets.UTF_8.name()
            );

            Context context = new Context();
            if (message.variables() != null) {
                context.setVariables(message.variables());
            }
            context.setVariable("subject", message.subject());

            String htmlContent = templateEngine.process(message.templateName(), context);

            helper.setFrom(new InternetAddress(mailProperties.fromAddress(), mailProperties.fromName()));
            helper.setTo(message.to());
            helper.setSubject(message.subject());
            helper.setText(htmlContent, true);
            for (EmailAttachment attachment : attachments) {
                helper.addAttachment(
                        attachment.filename(),
                        new ByteArrayResource(attachment.content()),
                        attachment.contentType()
                );
            }

            mailSender.send(mimeMessage);
            log.info("SMTP accepted email notification type={}", message.effectiveNotificationType());
        } catch (MessagingException | MailException | UnsupportedEncodingException ex) {
            throw new IllegalStateException("SMTP delivery attempt failed", ex);
        }
    }
}
