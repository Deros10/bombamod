package bomba;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.multiplayer.PlayerInfo;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.GameType;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.util.*;

public class BombaScreen extends Screen {
    static final String[] TABS = {"Gracze", "Atak", "Historia", "Ustawienia", "Motywy", "Powiad.", "Profil"};
    static final String[] ACCENT_NAMES = {"Turkus", "Fiolet", "Czerwień", "Niebieski", "Pomarańcz", "Różowy", "Złoty", "Limonka"};
    static final int[] ACCENT = {0xFF2EC4A6, 0xFF8855DD, 0xFFDD4444, 0xFF3366CC, 0xFFDD7722, 0xFFDD4488, 0xFFDDAA22, 0xFF88CC33};
    static final String[] GUI_THEME_NAMES = {"Midnight", "Glass", "Frost"};
    static final int[] GUI_THEME_TINT = {0xFF101014, 0xFF3A3A42, 0xFFBFD8E6};
    static final String SIGNATURE = "by Bezio";
    static int tab = 0, page = 0;
    static String target = null;
    static String search = "";
    static String popupTarget = null;
    static final Map<String, Long> cooldownUntil = new HashMap<>();
    static final long START_TIME = System.currentTimeMillis();
    private final List<String> lines = new ArrayList<>();
    private final List<Zone> zones = new ArrayList<>();
    private final List<PlayerCard> playerCards = new ArrayList<>();

    private int px1, py1, px2, py2, navY;
    private int[] g_mapRect = null;

    private record Zone(int x, int y, int w, int h, Runnable action) {
        boolean hit(double mx, double my) { return mx >= x && mx < x + w && my >= y && my < y + h; }
    }

    private record PlayerCard(int x, int y, int w, int h, PlayerInfo info, String extra) { }

    public BombaScreen() { super(Component.literal("Bomba Mod")); }

    private void button(String text, int x, int y, int w, Runnable action) {
        addRenderableWidget(Button.builder(Component.literal(text), b -> action.run())
            .bounds(x, y, w, 20).build());
    }

    private int contentX() { return px1 + 18; }
    private int contentY(int i) { return py1 + 34 + i * 22; }
    private int contentW() { return px2 - px1 - 36; }

    private void row(int i, String text, Runnable action) {
        button(text, contentX(), contentY(i), contentW(), action);
    }

    @Override
    protected void init() {
        lines.clear();
        zones.clear();
        playerCards.clear();
        int panelW = 460, panelH = 280;
        px1 = width / 2 - panelW / 2;
        py1 = height / 2 - panelH / 2;
        px2 = px1 + panelW;
        py2 = py1 + panelH;
        navY = py2 - 28;

        int navW = (panelW - 16) / TABS.length;
        for (int i = 0; i < TABS.length; i++) {
            int n = i;
            button(TABS[i], px1 + 8 + i * navW, navY, navW - 2,
                () -> { tab = n; page = 0; popupTarget = null; rebuildWidgets(); });
        }

        switch (tab) {
            case 0 -> { if (popupTarget != null) popup(); else players(); }
            case 1 -> attack();
            case 2 -> {
                List<String> h = Config.history;
                if (h.isEmpty()) lines.add("Brak ataków");
                lines.addAll(h.subList(Math.max(0, h.size() - 9), h.size()));
            }
            case 3 -> settings();
            case 4 -> themes();
            case 5 -> notifications();
            default -> profile();
        }
    }

    private void change(Runnable r) {
        r.run();
        Config.save();
        rebuildWidgets();
    }

    private void settings() {
        row(0, "Siła wybuchu: " + Config.power, () -> change(() -> Config.power = Config.power % 10 + 1));
        row(1, "Zapalnik: " + Config.fuse / 20 + " s", () -> change(() -> Config.fuse = Config.fuse % 100 + 20));
        row(2, "Przezroczystość panelu: " + Config.opacity + "%",
            () -> change(() -> Config.opacity = Config.opacity >= 100 ? 40 : Config.opacity + 10));
        row(3, (Config.rounded ? "Zaokrąglone rogi: WŁ" : "Zaokrąglone rogi: WYŁ"),
            () -> change(() -> Config.rounded = !Config.rounded));
    }

    private void themes() {
        int sw = 24, gap = 6;
        int startX = contentX();
        int y = contentY(0) + 10;
        for (int i = 0; i < ACCENT.length; i++) {
            int n = i;
            int x = startX + i * (sw + gap);
            zones.add(new Zone(x, y, sw, sw, () -> change(() -> Config.accent = n)));
        }
        int cardY = y + sw + 28;
        int cardW = (contentW() - 2 * 10) / 3, cardH = 46;
        for (int i = 0; i < GUI_THEME_NAMES.length; i++) {
            int n = i;
            int x = startX + i * (cardW + 10);
            zones.add(new Zone(x, cardY, cardW, cardH, () -> change(() -> Config.guiTheme = n)));
        }
        int segY = cardY + cardH + 26;
        int segW = (contentW() - 10) / 2;
        button("Rozpad" + (Config.closeAnim == 1 ? " ✔" : ""), startX, segY, segW, () -> change(() -> Config.closeAnim = 1));
        button("Fade" + (Config.closeAnim == 0 ? " ✔" : ""), startX + segW + 10, segY, segW, () -> change(() -> Config.closeAnim = 0));
    }

    private void notifications() {
        int startX = contentX();
        int mapY = contentY(0) + 24;
        int mapW = 110, mapH = 66;
        g_mapRect = new int[]{startX, mapY, mapW, mapH};
        int cs = 16;
        int[][] corners = {{startX, mapY}, {startX + mapW - cs, mapY}, {startX, mapY + mapH - cs}, {startX + mapW - cs, mapY + mapH - cs}};
        for (int i = 0; i < 4; i++) {
            int n = i;
            zones.add(new Zone(corners[i][0], corners[i][1], cs, cs, () -> change(() -> Config.notifCorner = n)));
        }
        int offX = startX + mapW + 30;
        button("X: " + Config.notifOffX + "  -", offX, mapY, 90, () -> change(() -> Config.notifOffX -= 4));
        button("+", offX + 94, mapY, 30, () -> change(() -> Config.notifOffX += 4));
        button("Y: " + Config.notifOffY + "  -", offX, mapY + 24, 90, () -> change(() -> Config.notifOffY -= 4));
        button("+", offX + 94, mapY + 24, 30, () -> change(() -> Config.notifOffY += 4));

        int segY = mapY + mapH + 20;
        int segW = (contentW() - 10) / 2;
        button("Pełny" + (Config.notifStyle == 0 ? " ✔" : ""), startX, segY, segW, () -> change(() -> Config.notifStyle = 0));
        button("Kompakt" + (Config.notifStyle == 1 ? " ✔" : ""), startX + segW + 10, segY, segW, () -> change(() -> Config.notifStyle = 1));
    }

    private void profile() {
        long secs = (System.currentTimeMillis() - START_TIME) / 1000;
        String userName = (minecraft != null && minecraft.getUser() != null) ? minecraft.getUser().getName() : "Nieznany";
        lines.add("Nick: " + userName);
        lines.add("Ataki w tej sesji: " + Config.history.size());
        lines.add("Czas sesji: " + (secs / 60) + ":" + String.format("%02d", secs % 60));
        lines.add("Wybrany cel: " + (target == null ? "brak" : target));
        lines.add("");
        lines.add("BombaMod v1.3 - licencja MIT");
    }

    private void players() {
        if (minecraft == null || minecraft.getConnection() == null) {
            lines.add("Brak połączenia z serwerem");
            return;
        }
        List<PlayerInfo> all = new ArrayList<>(minecraft.getConnection().getOnlinePlayers());
        all.sort(Comparator.comparing(p -> p.getProfile().getName(), String.CASE_INSENSITIVE_ORDER));
        List<PlayerInfo> matching = new ArrayList<>();
        for (PlayerInfo p : all) {
            if (search.isEmpty() || p.getProfile().getName().toLowerCase().contains(search.toLowerCase()))
                matching.add(p);
        }
        int barY = contentY(0);
        EditBox searchBox = new EditBox(font, contentX(), barY, contentW() - 70, 18, Component.literal("Szukaj"));
        searchBox.setValue(search);
        searchBox.setHint(Component.literal("Filtruj graczy..."));
        searchBox.setResponder(s -> {
            if (!search.equals(s)) {
                search = s;
                page = 0;
                rebuildWidgets();
            }
        });
        addRenderableWidget(searchBox);
        setInitialFocus(searchBox);
        lines.add(matching.size() + "/" + all.size());

        int gridY = barY + 28;
        int cols = 2, cardW = (contentW() - 10) / cols, cardH = 44;
        int perPage = 6;
        if (page * perPage >= matching.size()) page = 0;
        int end = Math.min(matching.size(), page * perPage + perPage);
        for (int i = page * perPage; i  {
                target = name;
                popupTarget = name;
                rebuildWidgets();
            });
        }
        if (matching.isEmpty()) lines.add("Brak graczy");
        if (matching.size() > perPage) {
            int navRowY = gridY + 3 * (cardH + 8) + 4;
