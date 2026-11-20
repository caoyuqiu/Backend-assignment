package com.yunshu.zhixue.common.captcha;

import com.yunshu.zhixue.common.exception.BizException;
import com.yunshu.zhixue.common.exception.ErrorCode;
import lombok.RequiredArgsConstructor;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Service;

import javax.imageio.ImageIO;
import java.awt.AlphaComposite;
import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Font;
import java.awt.Graphics2D;
import java.awt.GradientPaint;
import java.awt.RenderingHints;
import java.awt.geom.AffineTransform;
import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.security.SecureRandom;
import java.time.Duration;
import java.util.Base64;
import java.util.UUID;

/**
 * 图形验证码：Java2D 生成 PNG，验证码明文存 Redis，5 分钟有效，校验成功即失效。
 */
@Service
@RequiredArgsConstructor
public class CaptchaService {

    private static final String PREFIX = "ys:captcha:";
    private static final Duration TTL = Duration.ofMinutes(5);
    private static final char[] ALPHABET = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789".toCharArray();
    private static final Color[] COLORS = {
            new Color(0x69b1ff), new Color(0x95de64), new Color(0xffd666),
            new Color(0xff9c6b), new Color(0xd3adf7), new Color(0x5cdbd3)
    };

    private final StringRedisTemplate redis;
    private final SecureRandom random = new SecureRandom();

    public CaptchaVO generate() {
        String code = randomCode();
        String captchaId = UUID.randomUUID().toString().replace("-", "");
        redis.opsForValue().set(PREFIX + captchaId, code, TTL);
        return new CaptchaVO(captchaId, "data:image/png;base64," + render(code), (int) TTL.toSeconds());
    }

    /** 校验验证码；成功校验后立即删除，防止重放。 */
    public void verify(String captchaId, String input) {
        if (captchaId == null || captchaId.isBlank() || input == null || input.isBlank()) {
            throw new BizException(ErrorCode.AUTH_CAPTCHA_INVALID);
        }
        String key = PREFIX + captchaId;
        String expected = redis.opsForValue().get(key);
        if (expected == null) {
            throw new BizException(ErrorCode.AUTH_CAPTCHA_EXPIRED);
        }
        if (!expected.equalsIgnoreCase(input.trim())) {
            throw new BizException(ErrorCode.AUTH_CAPTCHA_INVALID);
        }
        redis.delete(key);
    }

    private String randomCode() {
        StringBuilder sb = new StringBuilder(4);
        for (int i = 0; i < 4; i++) {
            sb.append(ALPHABET[random.nextInt(ALPHABET.length)]);
        }
        return sb.toString();
    }

    private String render(String code) {
        int width = 120;
        int height = 40;
        BufferedImage image = new BufferedImage(width, height, BufferedImage.TYPE_INT_RGB);
        Graphics2D g = image.createGraphics();
        try {
            g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            g.setPaint(new GradientPaint(0, 0, new Color(12, 28, 48), width, height, new Color(6, 16, 30)));
            g.fillRect(0, 0, width, height);

            // 干扰线
            g.setStroke(new BasicStroke(1f));
            for (int i = 0; i < 6; i++) {
                g.setColor(new Color(40, 90, 150, 90));
                g.drawLine(random.nextInt(width), random.nextInt(height),
                        random.nextInt(width), random.nextInt(height));
            }

            // 字符
            Font font = new Font("Arial", Font.BOLD, 26);
            g.setFont(font);
            for (int i = 0; i < code.length(); i++) {
                g.setColor(COLORS[random.nextInt(COLORS.length)]);
                double theta = (random.nextDouble() - 0.5) * 0.5;
                int x = 14 + i * 26;
                int y = 29;
                AffineTransform old = g.getTransform();
                g.rotate(theta, x, y);
                g.drawString(String.valueOf(code.charAt(i)), x, y);
                g.setTransform(old);
            }

            // 噪点
            g.setComposite(AlphaComposite.getInstance(AlphaComposite.SRC_OVER, 0.35f));
            for (int i = 0; i < 30; i++) {
                g.setColor(Color.WHITE);
                g.fillOval(random.nextInt(width), random.nextInt(height), 2, 2);
            }
        } finally {
            g.dispose();
        }

        try (ByteArrayOutputStream out = new ByteArrayOutputStream()) {
            ImageIO.write(image, "png", out);
            return Base64.getEncoder().encodeToString(out.toByteArray());
        } catch (IOException e) {
            throw new BizException(ErrorCode.EXTERNAL_SERVICE_ERROR, "验证码生成失败");
        }
    }
}
