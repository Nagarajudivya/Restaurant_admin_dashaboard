package com.restaurantqr.common.storage;

import com.restaurantqr.common.exception.InvalidImageException;
import com.restaurantqr.common.exception.TooManyRequestsException;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.util.Iterator;
import java.util.Locale;
import java.util.Set;
import java.util.concurrent.Semaphore;
import javax.imageio.ImageIO;
import javax.imageio.ImageReader;
import javax.imageio.stream.ImageInputStream;
import org.springframework.stereotype.Component;

/**
 * Accepts only content that really decodes as JPEG or PNG, whatever its file name claims, and writes
 * a fresh image from the pixels. Hidden scripts and private data such as GPS position are dropped.
 */
@Component
public class ImageProcessor {

    private static final Set<String> ALLOWED_FORMATS = Set.of("jpeg", "png");
    private static final long MAX_PIXELS = 25_000_000;
    private static final int MAX_SIDE = 1600;

    /** One large image can need 200 MB while it is decoded, so many at once would exhaust the memory. */
    private final Semaphore slots = new Semaphore(2);

    public record Image(byte[] content, String extension) {
    }

    public Image process(byte[] upload) {
        if (!slots.tryAcquire()) {
            throw new TooManyRequestsException("Many images are being uploaded right now. Please try again.");
        }
        try {
            BufferedImage source = decode(upload);
            boolean transparent = source.getColorModel().hasAlpha();
            String format = transparent ? "png" : "jpg";
            ByteArrayOutputStream output = new ByteArrayOutputStream();
            ImageIO.write(redraw(source, transparent), format, output);
            return new Image(output.toByteArray(), format);
        } catch (IOException | IllegalArgumentException | IndexOutOfBoundsException e) {
            throw new InvalidImageException("This image is damaged or not supported");
        } finally {
            slots.release();
        }
    }

    private static BufferedImage decode(byte[] upload) throws IOException {
        try (ImageInputStream input = ImageIO.createImageInputStream(new ByteArrayInputStream(upload))) {
            Iterator<ImageReader> readers = ImageIO.getImageReaders(input);
            if (!readers.hasNext()) {
                throw new InvalidImageException("Upload a JPEG or PNG image");
            }
            ImageReader reader = readers.next();
            try {
                if (!ALLOWED_FORMATS.contains(reader.getFormatName().toLowerCase(Locale.ROOT))) {
                    throw new InvalidImageException("Upload a JPEG or PNG image");
                }
                reader.setInput(input);
                // Checked before decoding: a tiny file can expand to gigabytes of pixels.
                if ((long) reader.getWidth(0) * reader.getHeight(0) > MAX_PIXELS) {
                    throw new InvalidImageException("This image has too many pixels; use at most 25 megapixels");
                }
                return reader.read(0);
            } finally {
                reader.dispose();
            }
        }
    }

    private static BufferedImage redraw(BufferedImage source, boolean transparent) {
        double scale = Math.min(1.0, (double) MAX_SIDE / Math.max(source.getWidth(), source.getHeight()));
        int width = Math.max(1, (int) Math.round(source.getWidth() * scale));
        int height = Math.max(1, (int) Math.round(source.getHeight() * scale));
        BufferedImage target = new BufferedImage(width, height,
                transparent ? BufferedImage.TYPE_INT_ARGB : BufferedImage.TYPE_INT_RGB);
        Graphics2D graphics = target.createGraphics();
        graphics.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BICUBIC);
        graphics.drawImage(source, 0, 0, width, height, null);
        graphics.dispose();
        return target;
    }
}
