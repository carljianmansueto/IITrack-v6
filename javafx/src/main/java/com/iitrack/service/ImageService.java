package com.iitrack.service;

import javax.imageio.ImageIO;
import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.image.BufferedImage;
import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.UUID;

/**
 * Photo uploads: copies the chosen picture into assets/uploads/, shrinking it so the app stays fast.
 * Reports without a photo keep using the custom illustrations.
 */
public final class ImageService {
    public static final int MAX_SIDE = 900;
    private static final Path UPLOADS = Path.of("assets", "uploads");

    private ImageService() {}

    public static Path uploadsDir() { return UPLOADS; }

    /** @return the saved file's relative path, for example "assets/uploads/photo-1a2b3c.jpg" */
    public static String saveResized(File source) throws IOException {
        BufferedImage original = ImageIO.read(source);
        if (original == null) throw new IOException("That file is not a picture we can read.");
        double scale = Math.min(1.0, (double) MAX_SIDE / Math.max(original.getWidth(), original.getHeight()));
        int width = Math.max(1, (int) Math.round(original.getWidth() * scale));
        int height = Math.max(1, (int) Math.round(original.getHeight() * scale));
        // JPEG has no transparency, so draw onto white (this also copes with PNGs and GIFs).
        BufferedImage resized = new BufferedImage(width, height, BufferedImage.TYPE_INT_RGB);
        Graphics2D canvas = resized.createGraphics();
        try {
            canvas.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BILINEAR);
            canvas.setRenderingHint(RenderingHints.KEY_RENDERING, RenderingHints.VALUE_RENDER_QUALITY);
            canvas.setColor(Color.WHITE);
            canvas.fillRect(0, 0, width, height);
            canvas.drawImage(original, 0, 0, width, height, null);
        } finally {
            canvas.dispose();
        }
        Files.createDirectories(UPLOADS);
        Path target = UPLOADS.resolve("photo-" + UUID.randomUUID().toString().substring(0, 8) + ".jpg");
        if (!ImageIO.write(resized, "jpg", target.toFile())) throw new IOException("Could not save the photo.");
        return target.toString().replace('\\', '/');
    }

    /** Resolves a stored path (relative to the app folder, or an older absolute path) to a file. */
    public static File resolve(String storedPath) {
        return storedPath == null || storedPath.isBlank() ? null : new File(storedPath);
    }
}
