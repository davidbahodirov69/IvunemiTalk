import java.awt.*;
import java.awt.image.BufferedImage;
import java.nio.file.*;
import javax.imageio.ImageIO;

class DGramIcons {
    static final Path res = Path.of("TMessagesProj/src/main/res");
    static BufferedImage source;

    static BufferedImage render(int side, int art) {
        BufferedImage output = new BufferedImage(side, side, BufferedImage.TYPE_INT_RGB);
        Graphics2D g = output.createGraphics();
        g.setColor(new Color(source.getRGB(0, 0)));
        g.fillRect(0, 0, side, side);
        g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BICUBIC);
        int offset = (side - art) / 2;
        g.drawImage(source, offset, offset, art, art, null);
        g.dispose();
        return output;
    }

    static void save(BufferedImage image, Path path) throws Exception {
        Files.createDirectories(path.getParent());
        if (!ImageIO.write(image, "png", path.toFile())) throw new IllegalStateException("PNG encoder unavailable");
    }

    public static void main(String[] args) throws Exception {
        source = ImageIO.read(Path.of("Tools/DGram/original.png").toFile());
        if (source.getWidth() != 1254 || source.getHeight() != 1254) throw new IllegalStateException("Wrong source");
        String[] names = {"ldpi", "mdpi", "hdpi", "xhdpi", "xxhdpi", "xxxhdpi"};
        int[] densities = {120, 160, 240, 320, 480, 640};
        for (int i = 0; i < names.length; ++i) {
            int dpi = densities[i];
            Path dir = res.resolve("drawable-" + names[i]);
            int size = 48 * dpi / 160;
            save(render(size, size), dir.resolve("dgram_legacy.png"));
            int canvas = 108 * dpi / 160;
            int art = Math.round(60f * dpi / 160);
            BufferedImage layer = render(canvas, art);
            save(layer, dir.resolve("dgram_foreground.png"));
            save(render(288 * dpi / 160, 160 * dpi / 160), dir.resolve("dgram_splash_icon.png"));
            save(render(128 * dpi / 160, 128 * dpi / 160), dir.resolve("dgram_start_logo.png"));
            // Model the smallest circular mask and two larger superellipse launcher masks.
            for (int exponent : new int[]{2, 4, 6}) {
                BufferedImage preview = new BufferedImage(canvas, canvas, BufferedImage.TYPE_INT_ARGB);
                for (int y = 0; y < canvas; ++y) for (int x = 0; x < canvas; ++x) {
                    double dx = Math.abs((x + .5 - canvas / 2.0) * 108 / canvas);
                    double dy = Math.abs((y + .5 - canvas / 2.0) * 108 / canvas);
                    boolean inside = Math.pow(dx / 33, exponent) + Math.pow(dy / 33, exponent) <= 1;
                    int rgb = layer.getRGB(x, y);
                    int red = (rgb >> 16) & 255;
                    if (!inside && red > 155) throw new IllegalStateException("Bright detail clipped: " + names[i]);
                    if (inside) preview.setRGB(x, y, rgb);
                }
                save(preview, Path.of("icon-checks", names[i] + "-mask-" + exponent + ".png"));
            }
        }
    }
}
