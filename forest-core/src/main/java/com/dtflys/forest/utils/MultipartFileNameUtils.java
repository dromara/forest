package com.dtflys.forest.utils;

import java.nio.charset.StandardCharsets;

/**
 * Helpers for writing multipart file names that contain non-ASCII characters.
 * Receivers that parse part headers as Latin-1 mangle a UTF-8 {@code filename=}
 * value, so the RFC 5987 {@code filename*=UTF-8''...} form is sent alongside an
 * ASCII fallback; such receivers prefer {@code filename*} when both are present.
 */
public final class MultipartFileNameUtils {

    private MultipartFileNameUtils() {
    }

    public static boolean hasNonAscii(String fileName) {
        if (fileName == null) {
            return false;
        }
        for (int i = 0; i < fileName.length(); i++) {
            if (fileName.charAt(i) > 0x7F) {
                return true;
            }
        }
        return false;
    }

    public static String contentDisposition(String name, String fileName) {
        return "form-data; name=\"" + quoted(name) + "\"; filename=\"" + asciiFallback(fileName)
                + "\"; filename*=UTF-8''" + encodeRfc5987(fileName);
    }

    private static String quoted(String value) {
        if (value == null) {
            return "";
        }
        StringBuilder sb = new StringBuilder(value.length());
        for (int i = 0; i < value.length(); i++) {
            char c = value.charAt(i);
            sb.append(c == '"' || c < 0x20 || c == 0x7F ? '_' : c);
        }
        return sb.toString();
    }

    private static String asciiFallback(String fileName) {
        if (fileName == null) {
            return "";
        }
        StringBuilder sb = new StringBuilder(fileName.length());
        for (int i = 0; i < fileName.length(); i++) {
            char c = fileName.charAt(i);
            sb.append(c > 0x7F || c == '"' || c < 0x20 || c == 0x7F ? '_' : c);
        }
        return sb.toString();
    }

    private static String encodeRfc5987(String fileName) {
        if (fileName == null) {
            return "";
        }
        StringBuilder sb = new StringBuilder();
        for (byte b : fileName.getBytes(StandardCharsets.UTF_8)) {
            int c = b & 0xFF;
            if (isAttrChar(c)) {
                sb.append((char) c);
            } else {
                sb.append('%');
                sb.append(Character.toUpperCase(Character.forDigit(c >> 4, 16)));
                sb.append(Character.toUpperCase(Character.forDigit(c & 0xF, 16)));
            }
        }
        return sb.toString();
    }

    // RFC 5987 attr-char: ALPHA / DIGIT / "!" / "#" / "$" / "&" / "+" / "-" / "." /
    // "^" / "_" / "`" / "|" / "~"
    private static boolean isAttrChar(int c) {
        return (c >= 'a' && c <= 'z') || (c >= 'A' && c <= 'Z') || (c >= '0' && c <= '9')
                || c == '!' || c == '#' || c == '$' || c == '&' || c == '+' || c == '-'
                || c == '.' || c == '^' || c == '_' || c == '`' || c == '|' || c == '~';
    }
}
