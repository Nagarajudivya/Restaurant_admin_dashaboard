package com.restaurantqr.common.storage;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.restaurantqr.common.exception.InvalidImageException;
import com.restaurantqr.common.exception.TooManyRequestsException;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.util.concurrent.Semaphore;
import javax.imageio.ImageIO;
import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;

class ImageProcessorTest {

    private final ImageProcessor processor = new ImageProcessor();

    @Test
    void shrinksLargeImagesAndKeepsProportions() throws IOException {
        var result = processor.process(png(3200, 1000, BufferedImage.TYPE_INT_RGB));
        BufferedImage image = ImageIO.read(new ByteArrayInputStream(result.content()));
        assertThat(result.extension()).isEqualTo("jpg");
        assertThat(image.getWidth()).isEqualTo(1600);
        assertThat(image.getHeight()).isEqualTo(500);
    }

    @Test
    void keepsTransparencyAsPng() throws IOException {
        assertThat(processor.process(png(50, 50, BufferedImage.TYPE_INT_ARGB)).extension()).isEqualTo("png");
    }

    @Test
    void rejectsTooManyPixelsBeforeDecoding() throws IOException {
        byte[] huge = png(6000, 5000, BufferedImage.TYPE_BYTE_BINARY);
        assertThatThrownBy(() -> processor.process(huge))
                .isInstanceOf(InvalidImageException.class).hasMessageContaining("pixels");
    }

    @Test
    void decodesOnlyAFewImagesAtOnce() throws IOException {
        byte[] small = png(10, 10, BufferedImage.TYPE_INT_RGB);
        // Failed uploads must give their slot back.
        for (int i = 0; i < 5; i++) {
            assertThatThrownBy(() -> processor.process(new byte[] {1})).isInstanceOf(InvalidImageException.class);
        }
        assertThat(processor.process(small).extension()).isEqualTo("jpg");

        var slots = (Semaphore) ReflectionTestUtils.getField(processor, "slots");
        slots.drainPermits(); // as if other uploads were running
        assertThatThrownBy(() -> processor.process(small)).isInstanceOf(TooManyRequestsException.class);
    }

    private static byte[] png(int width, int height, int type) throws IOException {
        ByteArrayOutputStream output = new ByteArrayOutputStream();
        ImageIO.write(new BufferedImage(width, height, type), "png", output);
        return output.toByteArray();
    }
}
