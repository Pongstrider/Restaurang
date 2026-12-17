package miun.se.restaurang.review;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public final class MultipartFormData {

    public record Part(String fileName, String contentType, byte[] content) {}

    public static final class PayloadTooLargeException extends IOException {
        public PayloadTooLargeException() {
            super("Multipart-begäran är för stor.");
        }
    }

    private static final byte[] CRLF = new byte[] {13, 10};
    private static final byte[] HEADER_END = new byte[] {13, 10, 13, 10};
    private static final Pattern NAME = Pattern.compile("(?:^|;)\\s*name=\"([^\"]*)\"");
    private static final Pattern FILENAME = Pattern.compile("(?:^|;)\\s*filename=\"([^\"]*)\"");

    private final Map<String, String> fields;
    private final Map<String, Part> files;

    private MultipartFormData(Map<String, String> fields, Map<String, Part> files) {
        this.fields = fields;
        this.files = files;
    }

    public static MultipartFormData parse(InputStream input, String contentType, int maxBytes)
            throws IOException {
        String boundary = findBoundary(contentType);
        byte[] body = readLimited(input, maxBytes);
        byte[] marker = ("--" + boundary).getBytes(StandardCharsets.ISO_8859_1);
        byte[] delimiter = ("\r\n--" + boundary).getBytes(StandardCharsets.ISO_8859_1);
        Map<String, String> fields = new LinkedHashMap<>();
        Map<String, Part> files = new LinkedHashMap<>();

        int cursor = 0;
        if (!matches(body, cursor, marker)) {
            throw new IllegalArgumentException("Multipart-gränsen saknas.");
        }

        while (true) {
            cursor += marker.length;
            if (matches(body, cursor, new byte[] {'-', '-'})) {
                break;
            }
            if (!matches(body, cursor, CRLF)) {
                throw new IllegalArgumentException("Felaktig multipart-begäran.");
            }
            cursor += CRLF.length;

            int headerEnd = indexOf(body, HEADER_END, cursor);
            if (headerEnd < 0) {
                throw new IllegalArgumentException("Multipart-huvudet är ogiltigt.");
            }
            String headers = new String(body, cursor, headerEnd - cursor, StandardCharsets.ISO_8859_1);
            String disposition = headerValue(headers, "Content-Disposition");
            String name = parameter(disposition, NAME);
            if (name == null || name.isBlank()) {
                throw new IllegalArgumentException("Multipart-fält saknar namn.");
            }

            cursor = headerEnd + HEADER_END.length;
            int partEnd = indexOf(body, delimiter, cursor);
            if (partEnd < 0) {
                throw new IllegalArgumentException("Multipart-fältet avslutas inte korrekt.");
            }
            byte[] content = Arrays.copyOfRange(body, cursor, partEnd);
            String fileName = parameter(disposition, FILENAME);
            if (fileName != null) {
                files.put(name, new Part(fileName, headerValue(headers, "Content-Type"), content));
            } else {
                fields.put(name, new String(content, StandardCharsets.UTF_8));
            }

            cursor = partEnd + CRLF.length;
            if (!matches(body, cursor, marker)) {
                throw new IllegalArgumentException("Multipart-gränsen saknas efter ett fält.");
            }
        }

        return new MultipartFormData(fields, files);
    }

    public String field(String name) {
        return fields.get(name);
    }

    public boolean hasField(String name) {
        return fields.containsKey(name);
    }

    public Part file(String name) {
        return files.get(name);
    }

    private static String findBoundary(String contentType) {
        if (contentType == null || !contentType.toLowerCase().startsWith("multipart/form-data")) {
            throw new IllegalArgumentException("Begäran måste vara multipart/form-data.");
        }
        for (String parameter : contentType.split(";")) {
            String trimmed = parameter.trim();
            if (trimmed.regionMatches(true, 0, "boundary=", 0, 9)) {
                String boundary = trimmed.substring(9).trim();
                if (boundary.length() >= 2 && boundary.startsWith("\"") && boundary.endsWith("\"")) {
                    boundary = boundary.substring(1, boundary.length() - 1);
                }
                if (!boundary.isBlank() && boundary.length() <= 70
                        && boundary.chars().allMatch(ch -> ch >= 33 && ch <= 126)) {
                    return boundary;
                }
            }
        }
        throw new IllegalArgumentException("Multipart-gränsen saknas.");
    }

    private static byte[] readLimited(InputStream input, int maxBytes) throws IOException {
        ByteArrayOutputStream output = new ByteArrayOutputStream();
        byte[] buffer = new byte[8192];
        int total = 0;
        int read;
        while ((read = input.read(buffer)) != -1) {
            total += read;
            if (total > maxBytes) {
                throw new PayloadTooLargeException();
            }
            output.write(buffer, 0, read);
        }
        return output.toByteArray();
    }

    private static String headerValue(String headers, String name) {
        for (String line : headers.split("\r\n")) {
            int separator = line.indexOf(':');
            if (separator > 0 && line.substring(0, separator).trim().equalsIgnoreCase(name)) {
                return line.substring(separator + 1).trim();
            }
        }
        return null;
    }

    private static String parameter(String value, Pattern pattern) {
        if (value == null) {
            return null;
        }
        Matcher matcher = pattern.matcher(value);
        return matcher.find() ? matcher.group(1) : null;
    }

    private static boolean matches(byte[] source, int offset, byte[] target) {
        if (offset < 0 || offset + target.length > source.length) {
            return false;
        }
        for (int i = 0; i < target.length; i++) {
            if (source[offset + i] != target[i]) {
                return false;
            }
        }
        return true;
    }

    private static int indexOf(byte[] source, byte[] target, int from) {
        for (int i = from; i <= source.length - target.length; i++) {
            if (matches(source, i, target)) {
                return i;
            }
        }
        return -1;
    }
}
