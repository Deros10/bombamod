package bomba;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.multiplayer.PlayerInfo;
import net.minecraft.network.chat.Component;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.util.*;

public class BombaScreen extends Screen {
    static final String[] TABS = {"Gracze", "Atak", "Historia", "Ustawienia", "Motywy", "Profil"};
    static final String[] THEMES = {"Ciemny", "Czerwony", "Niebieski", "Zielony"};
    static final int[] COLORS = {0xE0202020, 0xE0551111, 0xE0112255, 0xE0114422};
    static int tab = 0, page = 0;
    static String target = null;
    private final List<String> lines = new ArrayList<>();

    public BombaScreen() { super(Component.literal("Bomba Mod")); }

    private void button(String text, int x, int y, int w, Runnable action) {
        addRenderableWidget(Button.builder(Component.literal(text), b -> action.run())
            .bounds(x, y, w, 20).build());
    }

    private void row(int i, String text, Runnable action) {
        button(text, width / 2 - 70, height / 2 - 60 + i * 22, 200, action);
    }

    @Override
    protected void init() {
        lines.clear();
        int left = width / 2 - 150;
        for (int i = 0; i < TABS.length; i++) {
            int n = i;
            button((tab == i ? "> " : "") + TABS[i], left, height / 2 - 60 + i * 22, 70,
                () -> { tab = n; rebuildWidgets(); });
        }
        switch (tab) {
            case 0 -> players();
            case 1 -> attack();
            case 2 -> {
                List<String> h = Config.history;
                if (h.isEmpty()) lines.add("Brak ataków");
                lines.addAll(h.subList(Math.max(0, h.size() - 9), h.size()));
            }
            case 3 -> {
                row(0, "Siła wybuchu: " + Config.power, () -> change(() -> Config.power = Config.power % 10 + 1));
                row(1, "Zapalnik: " + Config.fuse / 20 + " s", () -> change(() -> Config.fuse = Config.fuse % 100 + 20));
            }
            case 4 -> {
                for (int i = 0; i < THEMES.length; i++) {
                    int n = i;
                    row(i, (Config.theme == i ? "✔ " : "") + THEMES[i], () -> change(() -> Config.theme = n));
                }
            }
            default -> {
                lines.add("Nick: " + minecraft.getUser().getName());
                lines.add("Ataki w tej sesji: " + Config.history.size());
                lines.add("Wybrany cel: " + (target == null ? "brak" : target));
            }
        }
    }

    private void change(Runnable r) {
        r.run();
        Config.save();
        rebuildWidgets();
    }

    private void players() {
        List<String> names = new ArrayList<>();
        for (PlayerInfo p : minecraft.getConnection().getOnlinePlayers()) names.add(p.getProfile().getName());
        Collections.sort(names);
        if (page * 5 >= names.size()) page = 0;
        int end = Math.min(names.size(), page * 5 + 5);
        for (int i = page * 5; i < end; i++) {
            String name = names.get(i);
            row(i - page * 5, (name.equals(target) ? "✔ " : "") + name,
                () -> { target = name; rebuildWidgets(); });
        }
        if (names.size() > 5) row(5, "Następna strona", () -> { page++; rebuildWidgets(); });
    }

    private void attack() {
        if (target == null) {
            lines.add("Najpierw wybierz gracza w zakładce Gracze");
            return;
        }
        lines.add("Cel: " + target);
        row(1, "Bomba", () -> strike("Bomba", 1));
        row(2, "Potrójna bomba", () -> strike("Potrójna bomba", 3));
        row(3, "Deszcz bomb", () -> strike("Deszcz bomb", 10));
    }

    private void strike(String type, int count) {
        // Komendy sprawdza serwer: bez uprawnień operatora nic się nie stanie
        for (int i = 0; i < count; i++) {
            int dx = count == 1 ? 0 : (int) (Math.random() * 7) - 3;
            int dz = count == 1 ? 0 : (int) (Math.random() * 7) - 3;
            minecraft.getConnection().sendCommand("execute at " + target + " run summon tnt ~" + dx
                + " ~8 ~" + dz + " {fuse:" + Config.fuse + ",explosion_power:" + Config.power + "f}");
        }
        String time = LocalTime.now().format(DateTimeFormatter.ofPattern("HH:mm:ss"));
        Config.history.add(time + " " + type + " -> " + target);
    }

    @Override
    public void renderBackground(GuiGraphics g, int mouseX, int mouseY, float delta) {
        super.renderBackground(g, mouseX, mouseY, delta);
        g.fill(width / 2 - 160, height / 2 - 90, width / 2 + 140, height / 2 + 85, COLORS[Math.floorMod(Config.theme, COLORS.length)]);
    }

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float delta) {
        super.render(g, mouseX, mouseY, delta);
        g.drawCenteredString(font, "BOMBA MOD - " + TABS[tab], width / 2 - 10, height / 2 - 80, 0xFFFFFF);
        for (int i = 0; i < lines.size(); i++)
            g.drawString(font, lines.get(i), width / 2 - 70, height / 2 - 56 + i * 14, 0xFFFFFF);
    }

    @Override
    public boolean isPauseScreen() { return false; }
}
