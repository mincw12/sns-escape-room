package com.single.snsanimal.stage;

import com.single.snsanimal.global.error.BusinessException;
import com.single.snsanimal.global.error.ErrorCode;
import org.junit.jupiter.api.Test;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.util.Arrays;
import java.util.Random;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/** 이미지 검사(디코딩 · 크기 · 형식)와 보상 그림 썸네일 */
class ImageProcessorTest {

    /** 무늬가 있는 그림 (압축이 잘 안 돼서 원본이 크다) */
    private static BufferedImage noisy(int w, int h, int type) {
        var image = new BufferedImage(w, h, type);
        var random = new Random(7);
        for (int y = 0; y < h; y++) {
            for (int x = 0; x < w; x++) {
                image.setRGB(x, y, 0xFF000000 | random.nextInt(0x1000000));
            }
        }
        return image;
    }

    private static byte[] encode(BufferedImage image, String format) throws IOException {
        var out = new ByteArrayOutputStream();
        assertThat(ImageIO.write(image, format, out)).isTrue();
        return out.toByteArray();
    }

    private static BufferedImage decode(byte[] data) throws IOException {
        return ImageIO.read(new ByteArrayInputStream(data));
    }

    private static void assertInvalid(byte[] data, ImageFormat format) {
        assertThatThrownBy(() -> ImageProcessor.validateAndThumbnail(data, format, true))
                .isInstanceOf(BusinessException.class)
                .extracting("errorCode").isEqualTo(ErrorCode.INVALID_IMAGE);
    }

    @Test
    void 불투명한_그림의_썸네일은_긴_변_320px_JPEG이고_원본보다_작다() throws IOException {
        byte[] original = encode(noisy(800, 400, BufferedImage.TYPE_INT_RGB), "png");

        byte[] thumbnail = ImageProcessor.validateAndThumbnail(original, ImageFormat.PNG, true);

        assertThat(ImageFormat.detect(thumbnail)).contains(ImageFormat.JPEG);
        assertThat(ImageProcessor.thumbnailContentType(thumbnail)).isEqualTo("image/jpeg");
        BufferedImage image = decode(thumbnail);
        assertThat(image.getWidth()).isEqualTo(320);
        assertThat(image.getHeight()).isEqualTo(160);
        assertThat(thumbnail.length).isLessThan(original.length);
    }

    @Test
    void 알파_채널이_있어도_다_불투명하면_JPEG() throws IOException {
        byte[] original = encode(noisy(400, 800, BufferedImage.TYPE_INT_ARGB), "png");

        byte[] thumbnail = ImageProcessor.validateAndThumbnail(original, ImageFormat.PNG, true);

        assertThat(ImageFormat.detect(thumbnail)).contains(ImageFormat.JPEG);
        BufferedImage image = decode(thumbnail);
        assertThat(image.getWidth()).isEqualTo(160);
        assertThat(image.getHeight()).isEqualTo(320);
    }

    @Test
    void 투명한_픽셀이_있으면_PNG로_투명도를_지킨다() throws IOException {
        BufferedImage picture = noisy(640, 640, BufferedImage.TYPE_INT_ARGB);
        for (int y = 0; y < 320; y++) {
            for (int x = 0; x < 640; x++) {
                picture.setRGB(x, y, 0x00000000); // 위쪽 절반은 투명
            }
        }
        byte[] original = encode(picture, "png");

        byte[] thumbnail = ImageProcessor.validateAndThumbnail(original, ImageFormat.PNG, true);

        assertThat(ImageFormat.detect(thumbnail)).contains(ImageFormat.PNG);
        assertThat(ImageProcessor.thumbnailContentType(thumbnail)).isEqualTo("image/png");
        BufferedImage image = decode(thumbnail);
        assertThat(image.getWidth()).isEqualTo(320);
        assertThat(image.getRGB(10, 10) >>> 24).isZero();
        assertThat(image.getRGB(10, 300) >>> 24).isEqualTo(0xFF);
    }

    @Test
    void 썸네일이_원본보다_작지_않으면_저장하지_않는다() throws IOException {
        // 한 가지 색의 작은 PNG 는 아주 작아서 JPEG 썸네일이 더 크다
        byte[] original = encode(new BufferedImage(200, 100, BufferedImage.TYPE_INT_RGB), "png");

        assertThat(ImageProcessor.validateAndThumbnail(original, ImageFormat.PNG, true)).isNull();
    }

    @Test
    void 퍼즐_이미지는_검사만_하고_썸네일을_만들지_않는다() throws IOException {
        byte[] original = encode(noisy(800, 400, BufferedImage.TYPE_INT_RGB), "png");

        assertThat(ImageProcessor.validateAndThumbnail(original, ImageFormat.PNG, false)).isNull();
    }

    @Test
    void JPEG_원본도_받는다() throws IOException {
        byte[] original = encode(noisy(1200, 900, BufferedImage.TYPE_INT_RGB), "jpeg");

        byte[] thumbnail = ImageProcessor.validateAndThumbnail(original, ImageFormat.JPEG, true);

        assertThat(thumbnail).isNotNull();
        assertThat(decode(thumbnail).getWidth()).isEqualTo(320);
    }

    @Test
    void 시그니처와_실제_형식이_다르면_거절() throws IOException {
        byte[] png = encode(noisy(50, 50, BufferedImage.TYPE_INT_RGB), "png");

        assertInvalid(png, ImageFormat.JPEG);
    }

    @Test
    void 손상된_파일은_거절() throws IOException {
        byte[] png = encode(noisy(300, 300, BufferedImage.TYPE_INT_RGB), "png");

        assertInvalid(Arrays.copyOf(png, png.length / 2), ImageFormat.PNG); // 뒤가 잘림
        assertInvalid("not an image".getBytes(), ImageFormat.PNG);
    }

    @Test
    void 한_변이_8192px을_넘으면_거절() throws IOException {
        // 한 가지 색이라 파일은 작다 (디코딩 전에 크기로 거절된다)
        assertInvalid(encode(new BufferedImage(8193, 1, BufferedImage.TYPE_BYTE_GRAY), "png"), ImageFormat.PNG);
        assertThat(ImageProcessor.validateAndThumbnail(
                encode(new BufferedImage(8192, 1, BufferedImage.TYPE_BYTE_GRAY), "png"), ImageFormat.PNG, false)).isNull();
    }

    @Test
    void 전체_화소가_1600만을_넘으면_거절() throws IOException {
        assertInvalid(encode(new BufferedImage(4001, 4000, BufferedImage.TYPE_BYTE_BINARY), "png"), ImageFormat.PNG);
    }
}
