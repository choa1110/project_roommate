package com.hyun.project_roommate.service;

import java.awt.RenderingHints;
import java.awt.image.BufferedImage;
import java.io.*;
import java.util.Base64;
import javax.imageio.ImageIO;
import javax.imageio.stream.MemoryCacheImageInputStream;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

public final class PhotoCodec {
    private PhotoCodec() {}

    public static byte[] normalize(String base64, int limit) {
        if (base64 == null) return null;
        if (base64.length() > 4_200_000) throw new ResponseStatusException(HttpStatus.CONTENT_TOO_LARGE);
        try (var stream = new MemoryCacheImageInputStream(
                new ByteArrayInputStream(Base64.getDecoder().decode(base64)))) {
            var readers = ImageIO.getImageReaders(stream);
            if (!readers.hasNext()) throw new IOException();
            var reader = readers.next();
            try {
                String format = reader.getFormatName();
                if (!format.equalsIgnoreCase("JPEG") && !format.equalsIgnoreCase("PNG")) throw new IOException();
                reader.setInput(stream, true, true);
                int w = reader.getWidth(0), h = reader.getHeight(0);
                if (w > 10000 || h > 10000 || (long) w * h > 16_000_000) throw new IOException();
                double ratio = Math.min(1.0, (double) limit / Math.max(w, h));
                var result = new BufferedImage(Math.max(1,(int)(w*ratio)), Math.max(1,(int)(h*ratio)), BufferedImage.TYPE_INT_RGB);
                var g = result.createGraphics();
                try {
                    g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BILINEAR);
                    g.drawImage(reader.read(0), 0, 0, result.getWidth(), result.getHeight(), java.awt.Color.WHITE, null);
                } finally { g.dispose(); }
                var out = new ByteArrayOutputStream();
                ImageIO.write(result, "jpg", out);
                return out.toByteArray();
            } finally { reader.dispose(); }
        } catch (IllegalArgumentException | IOException badImage) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Invalid image");
        }
    }
}
