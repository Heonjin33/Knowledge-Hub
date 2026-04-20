package org.example.knowledgehub.service.impl;

import jakarta.annotation.Resource;
import org.example.knowledgehub.service.EmailService;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.stereotype.Service;

/**
 * 邮件发送服务实现
 */
@Service
public class EmailServiceImpl implements EmailService {

    @Resource
    private JavaMailSender javaMailSender;

    @Value("${spring.mail.username:knowledgehub@example.com}")
    private String fromEmail;

    /**
     * 邮箱发送消息
     * @param to      收件人邮箱
     * @param code    验证码
     * @param subject 邮件主题
     * @param content 邮件内容
     */
    @Override
    public void sendVerificationEmail(String to, String code, String subject, String content) {
        SimpleMailMessage message = new SimpleMailMessage();
        message.setFrom(fromEmail);
        message.setTo(to);
        message.setSubject(subject);
        message.setText(content);
        javaMailSender.send(message);
    }
}
