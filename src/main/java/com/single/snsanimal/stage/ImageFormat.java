package com.single.snsanimal.stage;

import java.util.Optional;

/**
 * 받는 이미지 형식. 파일 이름(확장자)이나 브라우저가 보낸 Content-Type 은 믿지 않고,
 * 파일 앞부분의 시그니처(매직 넘버)로 판별한다. SVG 는 스크립트를 담을 수 있어서 받지 않는다.
 */
public enum ImageFormat {

    PNG("image/png"),
    JPEG("image/jpeg"),
    WEBP("image/webp");

    private static final byte[] PNG_SIGNATURE = {(byte) 0x89, 'P', 'N', 'G', '\r', '\n', 0x1A, '\n'};
    private static final byte[] JPEG_SIGNATURE = {(byte) 0xFF, (byte) 0xD8, (byte) 0xFF};

    private final String contentType;

    ImageFormat(String contentType) {
        this.contentType = contentType;
    }

    public String contentType() {
        return contentType;
    }

    /** 파일 앞부분으로 형식을 판별한다. 받지 않는 형식이면 비어 있음 */
    public static Optional<ImageFormat> detect(byte[] data) {
        if (data == null) {
            return Optional.empty();
        }
        if (startsWith(data, PNG_SIGNATURE)) {
            return Optional.of(PNG);
        }
        if (startsWith(data, JPEG_SIGNATURE)) {
            return Optional.of(JPEG);
        }
        // WebP: "RIFF" + 파일 크기 4바이트 + "WEBP"
        if (data.length >= 12 && ascii(data, 0, "RIFF") && ascii(data, 8, "WEBP")) {
            return Optional.of(WEBP);
        }
        return Optional.empty();
    }

    private static boolean startsWith(byte[] data, byte[] prefix) {
        if (data.length < prefix.length) {
            return false;
        }
        for (int i = 0; i < prefix.length; i++) {
            if (data[i] != prefix[i]) {
                return false;
            }
        }
        return true;
    }

    private static boolean ascii(byte[] data, int offset, String text) {
        for (int i = 0; i < text.length(); i++) {
            if (data[offset + i] != (byte) text.charAt(i)) {
                return false;
            }
        }
        return true;
    }
}
