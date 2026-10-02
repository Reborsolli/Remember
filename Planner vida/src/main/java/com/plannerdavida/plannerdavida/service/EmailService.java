package com.plannerdavida.plannerdavida.service;

import jakarta.mail.internet.MimeMessage;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.mail.javamail.MimeMessageHelper;
import org.springframework.stereotype.Service;

@Service
public class EmailService {
    private static final Logger log = LoggerFactory.getLogger(EmailService.class);

    private final JavaMailSender mailSender;

    @Value("${app.mail.enabled:false}")
    private boolean enabled;

    @Value("${app.mail.from:rememberplanner@gmail.com}")
    private String from;

    public EmailService(JavaMailSender mailSender) {
        this.mailSender = mailSender;
    }

    public void sendAccountCreated(String name, String email) {
        if (!enabled) {
            log.info("E-mail de cadastro desativado. Destinatário: {}", email);
            return;
        }

        try {
            MimeMessage message = mailSender.createMimeMessage();
            MimeMessageHelper helper = new MimeMessageHelper(message, "UTF-8");

            helper.setFrom(from);
            helper.setTo(email);
            helper.setSubject("Sua conta Ré•Member foi criada 💚");

            String safeName = name == null || name.isBlank() ? "Olá" : name.trim();

            helper.setText("""
                    <div style="font-family:Arial,sans-serif;max-width:560px;margin:0 auto;color:#334044;line-height:1.6">
                      <h2 style="color:#527b68">Sua conta Ré•Member foi criada 💚</h2>
                      <p>Olá, %s!</p>
                      <p>Sua conta no Ré•Member foi criada com sucesso.</p>
                      <p>Agora você já pode acessar seu planner e começar a organizar sua rotina.</p>
                      <p style="margin-top:28px">Até lá,<br><strong>Equipe Ré•Member</strong></p>
                    </div>
                    """.formatted(escapeHtml(safeName)), true);

            mailSender.send(message);
            log.info("E-mail de criação de conta enviado para {}", email);
        } catch (Exception ex) {
            log.error("Não foi possível enviar o e-mail de criação de conta para {}", email, ex);
        }
    }

    private String escapeHtml(String value) {
        return value
                .replace("&", "&amp;")
                .replace("<", "&lt;")
                .replace(">", "&gt;")
                .replace("\"", "&quot;")
                .replace("'", "&#39;");
    }
}
