package miun.se.restaurang.review;

import jakarta.inject.Singleton;

import javax.imageio.IIOImage;
import javax.imageio.ImageIO;
import javax.imageio.ImageReader;
import javax.imageio.ImageWriteParam;
import javax.imageio.ImageWriter;
import javax.imageio.stream.ImageInputStream;
import javax.imageio.stream.ImageOutputStream;
import javax.imageio.stream.MemoryCacheImageInputStream;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.util.Iterator;
import java.util.Locale;
import java.util.UUID;

@Singleton
public class ReviewImageStore {

    public static final int MAX_UPLOAD_BYTES = 5 * 1024 * 1024;
    private static final int MAX_EDGE = 1600;
    private static final long MAX_PIXELS = 20_000_000L;
    private static final String DEFAULT_DIRECTORY = "C:\\dev\\restaurang-bilder";

    public record StoredImage(String fileName, String contentType) {}

    public StoredImage store(byte[] original) throws IOException {
        if (original == null || original.length == 0) {
            throw new IllegalArgumentException("Välj en bild.");
        }
        if (original.length > MAX_UPLOAD_BYTES) {
            throw new IllegalArgumentException("Bilden får vara högst 5 MB.");
        }

        NormalizedImage image = normalize(original);
        String extension = image.format().equals("jpeg") ? "jpg" : "png";
        String fileName = UUID.randomUUID() + "." + extension;
        Path destination = imageDirectory().resolve(fileName);
        Files.createDirectories(destination.getParent());
        Files.write(destination, image.bytes(), StandardOpenOption.CREATE_NEW, StandardOpenOption.WRITE);
        return new StoredImage(fileName, image.format().equals("jpeg") ? "image/jpeg" : "image/png");
    }

    public Path resolve(String fileName) {
        if (fileName == null || !fileName.matches(
                "(?i)[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}\\.(jpg|png)")) {
            return null;
        }
        return imageDirectory().resolve(fileName).normalize();
    }

    public String contentType(String fileName) {
        return fileName != null && fileName.toLowerCase(Locale.ROOT).endsWith(".png")
                ? "image/png" : "image/jpeg";
    }

    public void delete(String fileName) {
        Path path = resolve(fileName);
        if (path == null) {
            return;
        }
        try {
            Files.deleteIfExists(path);
        } catch (IOException ignored) {
            // Database cleanup must not fail because a rejected upload could not be removed.
        }
    }

    private Path imageDirectory() {
        String configured = System.getProperty("restaurang.imageDir", DEFAULT_DIRECTORY);
        if (configured == null || configured.isBlank()) {
            configured = DEFAULT_DIRECTORY;
        }
        return Path.of(configured).toAbsolutePath().normalize();
    }

    private NormalizedImage normalize(byte[] original) {
        try (ImageInputStream input = new MemoryCacheImageInputStream(new ByteArrayInputStream(original))) {
            Iterator<ImageReader> readers = ImageIO.getImageReaders(input);
            if (!readers.hasNext()) {
                throw new IllegalArgumentException("Bilden måste vara JPEG eller PNG.");
            }

            ImageReader reader = readers.next();
            try {
                reader.setInput(input, true, true);
                String format = reader.getFormatName().toLowerCase(Locale.ROOT);
                if (!format.equals("jpeg") && !format.equals("jpg") && !format.equals("png")) {
                    throw new IllegalArgumentException("Bilden måste vara JPEG eller PNG.");
                }

                int width = reader.getWidth(0);
                int height = reader.getHeight(0);
                if (width <= 0 || height <= 0 || (long) width * height > MAX_PIXELS) {
                    throw new IllegalArgumentException("Bildens upplösning är för stor.");
                }

                BufferedImage decoded = reader.read(0);
                if (decoded == null) {
                    throw new IllegalArgumentException("Bildfilen kunde inte läsas.");
                }
                String normalizedFormat = format.equals("png") ? "png" : "jpeg";
                return new NormalizedImage(encode(resizeAndCopy(decoded, normalizedFormat), normalizedFormat),
                        normalizedFormat);
            } finally {
                reader.dispose();
            }
        } catch (IOException e) {
            throw new IllegalArgumentException("Bildfilen är ogiltig eller skadad.", e);
        }
    }

    private BufferedImage resizeAndCopy(BufferedImage source, String format) {
        double scale = Math.min(1.0, (double) MAX_EDGE / Math.max(source.getWidth(), source.getHeight()));
        int width = Math.max(1, (int) Math.round(source.getWidth() * scale));
        int height = Math.max(1, (int) Math.round(source.getHeight() * scale));
        int imageType = format.equals("jpeg") ? BufferedImage.TYPE_INT_RGB : BufferedImage.TYPE_INT_ARGB;
        BufferedImage result = new BufferedImage(width, height, imageType);
        Graphics2D graphics = result.createGraphics();
        try {
            graphics.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BICUBIC);
            graphics.setRenderingHint(RenderingHints.KEY_RENDERING, RenderingHints.VALUE_RENDER_QUALITY);
            graphics.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            graphics.drawImage(source, 0, 0, width, height, null);
        } finally {
            graphics.dispose();
            source.flush();
        }
        return result;
    }

    private byte[] encode(BufferedImage image, String format) throws IOException {
        ByteArrayOutputStream bytes = new ByteArrayOutputStream();
        if (format.equals("png")) {
            if (!ImageIO.write(image, "png", bytes)) {
                throw new IOException("PNG-kodare saknas.");
            }
            image.flush();
            return bytes.toByteArray();
        }

        Iterator<ImageWriter> writers = ImageIO.getImageWritersByFormatName("jpeg");
        if (!writers.hasNext()) {
            throw new IOException("JPEG-kodare saknas.");
        }
        ImageWriter writer = writers.next();
        try (ImageOutputStream output = ImageIO.createImageOutputStream(bytes)) {
            writer.setOutput(output);
            ImageWriteParam parameters = writer.getDefaultWriteParam();
            if (parameters.canWriteCompressed()) {
                parameters.setCompressionMode(ImageWriteParam.MODE_EXPLICIT);
                parameters.setCompressionQuality(0.86f);
            }
            writer.write(null, new IIOImage(image, null, null), parameters);
        } finally {
            writer.dispose();
            image.flush();
        }
        return bytes.toByteArray();
    }

    private record NormalizedImage(byte[] bytes, String format) {}
}
