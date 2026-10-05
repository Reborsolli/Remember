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
        sendWelcomeEmail(name, email);
    }

    public void sendWelcomeEmail(String name, String email) {
        if (!enabled) {
            log.info("E-mail de boas-vindas desativado. Destinatário: {}", email);
            return;
        }

        try {
            MimeMessage message = mailSender.createMimeMessage();
            MimeMessageHelper helper = new MimeMessageHelper(message, "UTF-8");

            helper.setFrom(from);
            helper.setTo(email);
            helper.setSubject("Boas-vindas à Rê.Member 💚");

            String safeName = name == null || name.isBlank() ? "Olá" : name.trim();

            helper.setText("""
                    <div style="font-family:Arial,sans-serif;max-width:560px;margin:0 auto;color:#334044;line-height:1.6">
                      <h2 style="color:#527b68">Boas-vindas à Rê.Member 💚</h2>
                      <p>Olá, %s!</p>
                      <p>É um prazer ter você com a gente.</p>
                      <p>Sua conta na <strong>Rê.Member</strong> foi criada com sucesso pelo Google.</p>
                      <p>Agora você já pode acessar seu planner e começar a organizar sua rotina, seus hábitos, suas metas e seus compromissos.</p>
                      <p style="margin-top:28px">Até lá,<br><strong>Equipe Rê.Member</strong></p>
                    </div>
                    """.formatted(escapeHtml(safeName)), true);

            mailSender.send(message);
            log.info("E-mail de boas-vindas enviado para {}", email);
        } catch (Exception ex) {
            // O envio de e-mail não deve impedir a criação da sessão/login.
            // A falha fica registrada no backend para diagnóstico.
            log.error("Não foi possível enviar o e-mail de boas-vindas para {}", email, ex);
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