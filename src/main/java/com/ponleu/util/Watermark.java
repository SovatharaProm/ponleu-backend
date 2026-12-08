package com.ponleu.util;

import java.awt.AlphaComposite;
import java.awt.Color;
import java.awt.Font;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.UncheckedIOException;
import javax.imageio.ImageIO;

public final class Watermark {

    private static final float OPACITY = 0.45f;
    private static final double ANGLE = -Math.PI / 6;

    private Watermark() {
    }

    public static byte[] apply(byte[] image, String contentType, String text) {
        try {
            BufferedImage source = ImageIO.read(new ByteArrayInputStream(image));
            if (source == null) {
                throw new IllegalArgumentException("Stored document is not a readable image");
            }
            BufferedImage marked = new BufferedImage(source.getWidth(), source.getHeight(), BufferedImage.TYPE_INT_RGB);
            Graphics2D graphics = marked.createGraphics();
            graphics.drawImage(source, 0, 0, null);
            graphics.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
            graphics.setComposite(AlphaComposite.getInstance(AlphaComposite.SRC_OVER, OPACITY));
            graphics.setColor(Color.RED);
            int fontSize = Math.max(12, source.getWidth() / 28);
            graphics.setFont(new Font(Font.SANS_SERIF, Font.BOLD, fontSize));
            graphics.rotate(ANGLE, source.getWidth() / 2.0, source.getHeight() / 2.0);
            for (int y = -source.getHeight(); y < source.getHeight() * 2; y += fontSize * 4) {
                for (int x = -source.getWidth(); x < source.getWidth() * 2; x += graphics.getFontMetrics().stringWidth(text) + fontSize * 2) {
                    graphics.drawString(text, x, y);
                }
            }
            graphics.dispose();
            ByteArrayOutputStream output = new ByteArrayOutputStream();
            ImageIO.write(marked, "image/png".equals(contentType) ? "png" : "jpg", output);
            return output.toByteArray();
        } catch (IOException exception) {
            throw new UncheckedIOException(exception);
        }
    }
}
