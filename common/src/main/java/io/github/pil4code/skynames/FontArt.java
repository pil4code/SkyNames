package io.github.pil4code.skynames;

import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.util.regex.Pattern;
import javax.imageio.ImageIO;
import net.minecraft.resources.Identifier;
import net.minecraft.server.packs.resources.ResourceManager;

/**
 * Makes the font effects while Minecraft loads fonts, from whichever font picture is in use, so they match resource packs.
 * A picture is asked for as skynames:generated/effect/source.rows.png.
 */
public final class FontArt {
    private static final Pattern REQUEST = Pattern.compile("textures/generated/([a-z_]+)/([a-z_]+)\\.([0-9]+)\\.png");
    private static final int COLUMNS = 16;

    /** Set once Minecraft asks here for pictures. Until then the effect fonts would only show boxes. */
    static volatile boolean connected;

    private FontArt() {}

    /** The generated picture, or null when Minecraft is asking for an ordinary file. */
    public static InputStream open(ResourceManager resources, Identifier file) throws IOException {
        connected = true;
        if (!file.getNamespace().equals("skynames")) return null;
        var request = REQUEST.matcher(file.getPath());
        if (!request.matches()) return null;
        try (InputStream source = resources.open(Identifier.withDefaultNamespace("textures/font/" + request.group(2) + ".png"))) {
            byte[] original = source.readAllBytes();
            try {
                BufferedImage image = ImageIO.read(new ByteArrayInputStream(original));
                if (image == null) throw new IOException("not a picture");
                var bytes = new ByteArrayOutputStream();
                ImageIO.write(draw(image, request.group(1), Integer.parseInt(request.group(3))), "png", bytes);
                return new ByteArrayInputStream(bytes.toByteArray());
            } catch (IOException | RuntimeException problem) {
                // One missing picture would turn the whole font into boxes. Plain letters are better.
                org.slf4j.LoggerFactory.getLogger("SkyNames").error("Could not draw the {} font", request.group(1), problem);
                return new ByteArrayInputStream(original);
            }
        }
    }

    static BufferedImage draw(BufferedImage source, String effect, int rows) {
        int cellWidth = source.getWidth() / COLUMNS, cellHeight = source.getHeight() / rows;
        // Finer than one font pixel, unless a resource pack already has a detailed font.
        // Minecraft keeps every font picture in memory, so only as fine as needed.
        int detail = cellWidth <= 12 ? 4 : cellWidth <= 24 ? 2 : 1;
        var result = new BufferedImage(COLUMNS * cellWidth * detail, rows * cellHeight * detail, BufferedImage.TYPE_INT_ARGB);
        for (int row = 0; row < rows; row++) {
            for (int column = 0; column < COLUMNS; column++) {
                boolean[][] letter = read(source, column * cellWidth, row * cellHeight, cellWidth, cellHeight);
                if (letter == null) continue;
                boolean[][] drawn = apply(effect, letter, detail);
                int left = column * cellWidth * detail, top = row * cellHeight * detail;
                for (int y = 0; y < drawn.length; y++) {
                    for (int x = 0; x < drawn[y].length; x++) if (drawn[y][x]) result.setRGB(left + x, top + y, 0xFFFFFFFF);
                }
            }
        }
        return result;
    }

    private static boolean[][] read(BufferedImage image, int left, int top, int width, int height) {
        var letter = new boolean[height][width];
        boolean any = false;
        for (int y = 0; y < height; y++) {
            for (int x = 0; x < width; x++) any |= letter[y][x] = image.getRGB(left + x, top + y) >>> 24 > 60;
        }
        return any ? letter : null;
    }

    private static boolean at(boolean[][] letter, int x, int y) {
        return y >= 0 && y < letter.length && x >= 0 && x < letter[0].length && letter[y][x];
    }

    private static boolean[][] apply(String effect, boolean[][] letter, int detail) {
        int height = letter.length, width = letter[0].length, right = 0;
        for (boolean[] line : letter) for (int x = 0; x < width; x++) if (line[x]) right = Math.max(right, x);
        var out = new boolean[height * detail][width * detail];
        // One pixel of the standard 8-pixel letters, so effects look alike in detailed resource packs.
        int unit = detail * Math.max(1, width / 8), edge = Math.max(1, unit / 3);
        for (int y = 0; y < out.length; y++) {
            for (int x = 0; x < out[0].length; x++) {
                int px = x / detail, py = y / detail, ix = x % unit, iy = y % unit;
                boolean solid = at(letter, px, py);
                out[y][x] = switch (effect) {
                    case "upside_down" -> px <= right && at(letter, right - px, height - 1 - py);
                    case "mirrored" -> px <= right && at(letter, right - px, py);
                    case "hollow" -> {
                        boolean border = false;
                        for (int dy = -edge; dy <= edge; dy += edge) {
                            for (int dx = -edge; dx <= edge; dx += edge) {
                                border |= !at(letter, Math.floorDiv(x + dx, detail), Math.floorDiv(y + dy, detail));
                            }
                        }
                        yield solid && border;
                    }
                    case "chunky" -> solid || at(letter, Math.floorDiv(x - unit / 2, detail), py)
                            || at(letter, px, Math.floorDiv(y - edge, detail));
                    case "glitch" -> {
                        int[] shift = {0, 0, 1, 1, 0, -1, 0, 0};
                        int moved = x - (shift[y / unit % shift.length] + 1) * Math.max(1, unit / 2);
                        yield moved >= 0 && at(letter, moved / detail, py);
                    }
                    case "stripes" -> solid && iy < unit - edge;
                    case "dots" -> solid && Math.hypot(ix + 0.5 - unit / 2.0, iy + 0.5 - unit / 2.0) <= unit * 0.48;
                    case "sliced" -> solid && Math.abs(y + 0.45 * x - 0.62 * (height - 1) * detail) > unit * 0.42;
                    default -> solid;
                };
            }
        }
        return out;
    }
}
