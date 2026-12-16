package com.single.snsanimal.stage;

import com.single.snsanimal.global.error.BusinessException;
import com.single.snsanimal.global.error.ErrorCode;

import javax.imageio.IIOImage;
import javax.imageio.ImageIO;
import javax.imageio.ImageWriteParam;
import javax.imageio.stream.MemoryCacheImageInputStream;
import javax.imageio.stream.MemoryCacheImageOutputStream;
import java.awt.RenderingHints;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;

/**
 * 올린 이미지를 실제로 디코딩해서 검사하고, 보상 그림이면 보관함 미리보기(썸네일)를 만든다.
 * 썸네일: 긴 변 320px. 투명한 픽셀이 있으면 PNG, 없으면 JPEG (사진 같은 그림을 PNG 로 두면 원본보다 커진다).
 * 만든 썸네일이 원본보다 작지 않으면 저장하지 않는다 (null) — 그때 보관함은 원본을 쓴다.
 */
final class ImageProcessor {

    static final int MAX_SIDE = 8192;
    static final long MAX_PIXELS = 16_000_000;
    static final int THUMBNAIL_SIDE = 320;
    private static final float JPEG_QUALITY = 0.85f;

    private ImageProcessor() {}

    /** 검사만 하고, reward 이면 썸네일을 돌려준다 (필요 없으면 null). 조건에 어긋나면 INVALID_IMAGE */
    static byte[] validateAndThumbnail(byte[] data, ImageFormat format, boolean reward) {
        try (var input = new MemoryCacheImageInputStream(new ByteArrayInputStream(data))) {
            var reader = ImageIO.getImageReaders(input).next();
            try {
                reader.setInput(input);
                int w = reader.getWidth(0);
                int h = reader.getHeight(0);
                if (w <= 0 || h <= 0 || w > MAX_SIDE || h > MAX_SIDE || (long) w * h > MAX_PIXELS
                        || !reader.getFormatName().equalsIgnoreCase(format.name())) {
                    throw new IOException();
                }
                reader.addIIOReadWarningListener((source, warning) -> {
                    throw new IllegalArgumentException(warning);
                });
                BufferedImage original = reader.read(0);
                if (!reward) return null;
                byte[] thumbnail = thumbnail(original);
                return thumbnail.length < data.length ? thumbnail : null;
            } finally {
                reader.dispose();
            }
        } catch (IOException | RuntimeException invalid) {
            throw new BusinessException(ErrorCode.INVALID_IMAGE);
        }
    }

    /** 썸네일 데이터의 형식 (PNG 또는 JPEG). 저장할 때 따로 적지 않고 데이터 앞부분으로 판별한다 */
    static String thumbnailContentType(byte[] thumbnail) {
        return ImageFormat.detect(thumbnail).orElse(ImageFormat.PNG).contentType();
    }

    private static byte[] thumbnail(BufferedImage original) throws IOException {
        double scale = Math.min(1, (double) THUMBNAIL_SIDE / Math.max(original.getWidth(), original.getHeight()));
        int w = Math.max(1, (int) Math.round(original.getWidth() * scale));
        int h = Math.max(1, (int) Math.round(original.getHeight() * scale));
        var argb = scaled(original, w, h, BufferedImage.TYPE_INT_ARGB);
        if (hasTransparency(argb)) {
            var out = new ByteArrayOutputStream();
            ImageIO.write(argb, "png", out);
            return out.toByteArray();
        }
        // JPEG 은 알파 채널이 있으면 저장하지 못한다 → RGB 로 다시 그린다
        return jpeg(scaled(argb, w, h, BufferedImage.TYPE_INT_RGB));
    }

    private static BufferedImage scaled(BufferedImage source, int w, int h, int type) {
        var target = new BufferedImage(w, h, type);
        var g = target.createGraphics();
        try {
            g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BICUBIC);
            g.setRenderingHint(RenderingHints.KEY_RENDERING, RenderingHints.VALUE_RENDER_QUALITY);
            g.drawImage(source, 0, 0, w, h, null);
        } finally {
            g.dispose();
        }
        return target;
    }

    /** 알파 채널이 있어도 실제로 다 불투명하면 false */
    private static boolean hasTransparency(BufferedImage argb) {
        for (int y = 0; y < argb.getHeight(); y++) {
            for (int x = 0; x < argb.getWidth(); x++) {
                if ((argb.getRGB(x, y) >>> 24) != 0xFF) return true;
            }
        }
        return false;
    }

    private static byte[] jpeg(BufferedImage rgb) throws IOException {
        var writer = ImageIO.getImageWritersByFormatName("jpeg").next();
        var out = new ByteArrayOutputStream();
        try (var stream = new MemoryCacheImageOutputStream(out)) {
            writer.setOutput(stream);
            ImageWriteParam param = writer.getDefaultWriteParam();
            param.setCompressionMode(ImageWriteParam.MODE_EXPLICIT);
            param.setCompressionQuality(JPEG_QUALITY);
            writer.write(null, new IIOImage(rgb, null, null), param);
        } finally {
            writer.dispose();
        }
        return out.toByteArray();
    }
}
