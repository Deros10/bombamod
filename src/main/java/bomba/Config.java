package bomba;

import net.fabricmc.loader.api.FabricLoader;
import java.io.*;
import java.nio.file.*;
import java.util.*;

public class Config {
    static int theme = 0, power = 4, fuse = 40, opacity = 88;
    static boolean rounded = true;
    static final List<String> history = new ArrayList<>();
    static final Path FILE = FabricLoader.getInstance().getConfigDir().resolve("bombamod.properties");

    static void load() {
        try (Reader r = Files.newBufferedReader(FILE)) {
            Properties p = new Properties();
            p.load(r);
            theme = Integer.parseInt(p.getProperty("theme", "0"));
            power = Integer.parseInt(p.getProperty("power", "4"));
            fuse = Integer.parseInt(p.getProperty("fuse", "40"));
            opacity = Integer.parseInt(p.getProperty("opacity", "88"));
            rounded = Boolean.parseBoolean(p.getProperty("rounded", "true"));
        } catch (IOException | NumberFormatException ignored) { }
    }

    static void save() {
        Properties p = new Properties();
        p.setProperty("theme", "" + theme);
        p.setProperty("power", "" + power);
        p.setProperty("fuse", "" + fuse);
        p.setProperty("opacity", "" + opacity);
        p.setProperty("rounded", "" + rounded);
        try (Writer w = Files.newBufferedWriter(FILE)) { p.store(w, null); }
        catch (IOException ignored) { }
    }
}
