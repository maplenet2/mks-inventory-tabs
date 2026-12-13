import java.awt.image.BufferedImage;
import java.io.File;
import java.io.InputStream;
import java.nio.file.*;
import java.util.*;
import java.util.zip.ZipEntry;
import java.util.zip.ZipFile;
import javax.imageio.ImageIO;

/**
 * Makes the dark copies of other mods' GUI textures for the built-in "dark menus" pack (phase 7).
 *
 * Run from the mod folder:  java tools/DarkTextures.java <instance mods folder>
 * Reads tools/dark-textures.txt, takes each texture from the installed mod jar, and writes the dark copy to
 * src/main/resources/resourcepacks/dark_menus/assets/...
 *
 * Rule, learned from the "Default Dark Mode" pack (vanilla container textures vs its copies): every grey is multiplied
 * by 0.4 (C6C6C6 -> 4F4F4F, 8B8B8B -> 383838, FFFFFF -> 666666, 555555 -> 222222, 373737 -> 161616, 000000 stays).
 * Near-greys (channels within TOLERANCE of each other) get the same factor per channel; coloured pixels and
 * transparent pixels are kept. Per-texture rectangles (x,y,w,h;...): keep= copied unchanged; white= near-whites stay
 * (white glyphs on buttons stay white, as button text does in the dark pack); dark= greys below 0x80 stay (parts that
 * were dark already, e.g. Just Leveling's stat buttons, would otherwise turn black).
 */
public class DarkTextures {
    static final double FACTOR = 0.4;
    static final int TOLERANCE = 12;
    static final int WHITE_FROM = 0xE6; // white=: greys at least this light stay (white glyphs on buttons)
    static final int DARK_BELOW = 0x80; // dark=: greys darker than this stay (parts that were dark already)

    public static void main(String[] args) throws Exception {
        if (args.length != 1) throw new IllegalArgumentException("usage: java tools/DarkTextures.java <mods folder>");
        Path mods = Path.of(args[0]);
        Path out = Path.of("src/main/resources/resourcepacks/dark_menus");
        for (String raw : Files.readAllLines(Path.of("tools/dark-textures.txt"))) {
            String line = raw.strip();
            if (line.isEmpty() || line.startsWith("#")) continue;
            String[] f = line.split("\\s+");
            String jarPrefix = f[0], asset = f[1];
            Map<String, List<int[]>> opts = new HashMap<>();
            for (int i = 2; i < f.length; i++) {
                int eq = f[i].indexOf('=');
                String key = eq < 0 ? "" : f[i].substring(0, eq);
                if (!List.of("keep", "white", "dark").contains(key)) throw new IllegalArgumentException("bad option " + f[i]);
                for (String r : f[i].substring(eq + 1).split(";")) {
                    opts.computeIfAbsent(key, k -> new ArrayList<>()).add(Arrays.stream(r.split(",")).mapToInt(Integer::parseInt).toArray());
                }
            }
            File jar = findJar(mods, jarPrefix);
            try (ZipFile zip = new ZipFile(jar)) {
                String source = jarPrefix.contains("!") ? jarPrefix : jar.getName();
                ZipEntry e = zip.getEntry(asset);
                if (e == null) throw new IllegalStateException(asset + " not in " + source);
                BufferedImage img;
                try (InputStream in = zip.getInputStream(e)) { img = ImageIO.read(in); }
                BufferedImage dark = darken(img, opts);
                Path target = out.resolve(asset);
                Files.createDirectories(target.getParent());
                ImageIO.write(dark, "png", target.toFile());
                System.out.println(source + " " + asset + " -> " + target);
            }
        }
    }

    /** "<outer prefix>!<inner prefix>" reads a jar bundled in META-INF/jarjar/ of the outer one (e.g. TerraCurio in Confluence). */
    static File findJar(Path mods, String spec) throws Exception {
        int bang = spec.indexOf('!');
        if (bang < 0) return findTopJar(mods, spec);
        File outer = findTopJar(mods, spec.substring(0, bang));
        String inner = "META-INF/jarjar/" + spec.substring(bang + 1);
        try (ZipFile zip = new ZipFile(outer)) {
            List<? extends ZipEntry> hits = zip.stream().filter(z -> z.getName().startsWith(inner) && z.getName().endsWith(".jar")).toList();
            if (hits.size() != 1) throw new IllegalStateException("expected one " + inner + "*.jar in " + outer.getName() + ", found " + hits);
            Path tmp = Files.createTempFile("darktextures-", ".jar");
            tmp.toFile().deleteOnExit();
            try (InputStream in = zip.getInputStream(hits.get(0))) { Files.copy(in, tmp, StandardCopyOption.REPLACE_EXISTING); }
            return tmp.toFile();
        }
    }

    static File findTopJar(Path mods, String prefix) throws Exception {
        try (var s = Files.list(mods)) {
            List<Path> hits = s.filter(p -> p.getFileName().toString().startsWith(prefix) && p.toString().endsWith(".jar")).toList();
            if (hits.size() != 1) throw new IllegalStateException("expected one jar starting with " + prefix + ", found " + hits);
            return hits.get(0).toFile();
        }
    }

    static BufferedImage darken(BufferedImage src, Map<String, List<int[]>> opts) {
        List<int[]> keep = opts.getOrDefault("keep", List.of()), white = opts.getOrDefault("white", List.of()), dark = opts.getOrDefault("dark", List.of());
        int w = src.getWidth(), h = src.getHeight();
        BufferedImage dst = new BufferedImage(w, h, BufferedImage.TYPE_INT_ARGB);
        for (int y = 0; y < h; y++) {
            for (int x = 0; x < w; x++) {
                int c = src.getRGB(x, y);
                boolean unchanged = in(keep, x, y)
                        || in(white, x, y) && isGrey(c) && lum(c) >= WHITE_FROM
                        || in(dark, x, y) && isGrey(c) && lum(c) < DARK_BELOW;
                dst.setRGB(x, y, unchanged ? c : darkenPixel(c));
            }
        }
        return dst;
    }

    static boolean in(List<int[]> rects, int x, int y) {
        for (int[] r : rects) if (x >= r[0] && y >= r[1] && x < r[0] + r[2] && y < r[1] + r[3]) return true;
        return false;
    }

    static int darkenPixel(int c) {
        int a = c >>> 24;
        if (a == 0) return c;
        int r = (c >> 16) & 0xFF, g = (c >> 8) & 0xFF, b = c & 0xFF;
        int max = Math.max(r, Math.max(g, b)), min = Math.min(r, Math.min(g, b));
        if (max - min > TOLERANCE) return c; // coloured: keep
        return (a << 24) | (scale(r) << 16) | (scale(g) << 8) | scale(b);
    }

    static boolean isGrey(int c) {
        int r = (c >> 16) & 0xFF, g = (c >> 8) & 0xFF, b = c & 0xFF;
        return (c >>> 24) != 0 && Math.max(r, Math.max(g, b)) - Math.min(r, Math.min(g, b)) <= TOLERANCE;
    }

    static int lum(int c) {
        return Math.max((c >> 16) & 0xFF, Math.max((c >> 8) & 0xFF, c & 0xFF));
    }

    static int scale(int v) {
        return (int) Math.round(v * FACTOR);
    }
}
