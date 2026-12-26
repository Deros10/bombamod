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
    private int mapX, mapY, mapW, mapH;
    private boolean hasMap = false;

    private record Zone(int x, int y, int w, int h, Runnable action) {
        boolean hit(double mx, double my) { return mx >= x && (x + w) > mx && my >= y && (y + h) > my; }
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
        hasMap = false;
        int panelW = 460, panelH = 280;
        px1 = width / 2 - panelW / 2;
        py1 = height / 2 - panelH / 2;
        px2 = px1 + panelW;
        py2 = py1 + panelH;
        navY = py2 - 28;

        int navW = (panelW - 16) / TABS.length;
        for (int i = 0; TABS.length > i; i++) {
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
        for (int i = 0; ACCENT.length > i; i++) {
            int n = i;
            int x = startX + i * (sw + gap);
            zones.add(new Zone(x, y, sw, sw, () -> change(() -> Config.accent = n)));
        }
        int cardY = y + sw + 28;
        int cardW = (contentW() - 2 * 10) / 3, cardH = 46;
        for (int i = 0; GUI_THEME_NAMES.length > i; i++) {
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
        int mY = contentY(0) + 24;
        int mW = 110, mH = 66;
        mapX = startX;
        mapY = mY;
        mapW = mW;
        mapH = mH;
        hasMap = true;
        int cs = 16;
        zones.add(new Zone(startX, mY, cs, cs, () -> change(() -> Config.notifCorner = 0)));
        zones.add(new Zone(startX + mW - cs, mY, cs, cs, () -> change(() -> Config.notifCorner = 1)));
        zones.add(new Zone(startX, mY + mH - cs, cs, cs, () -> change(() -> Config.notifCorner = 2)));
        zones.add(new Zone(startX + mW - cs, mY + mH - cs, cs, cs, () -> change(() -> Config.notifCorner = 3)));

        int offX = startX + mW + 30;
        button("X: " + Config.notifOffX + "  -", offX, mY, 90, () -> change(() -> Config.notifOffX -= 4));
        button("+", offX + 94, mY, 30, () -> change(() -> Config.notifOffX += 4));
        button("Y: " + Config.notifOffY + "  -", offX, mY + 24, 90, () -> change(() -> Config.notifOffY -= 4));
        button("+", offX + 94, mY + 24, 30, () -> change(() -> Config.notifOffY += 4));

        int segY = mY + mH + 20;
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
        for (int i = page * perPage; end > i; i++) {
            PlayerInfo info = matching.get(i);
            int idx = i - page * perPage;
            int col = idx % cols, rowI = idx / cols;
            int cx = contentX() + col * (cardW + 10);
            int cy = gridY + rowI * (cardH + 8);
            String name = info.getProfile().getName();
            String extra = "online";
            Player entity = minecraft.level == null ? null : minecraft.level.getPlayerByUUID(info.getProfile().getId());
            if (entity != null && minecraft.player != null) {
                double d = minecraft.player.distanceTo(entity);
                extra = Math.round(d) + "m w zasięgu";
            }
            playerCards.add(new PlayerCard(cx, cy, cardW, cardH, info, extra));
            button("Atak", cx + cardW - 66, cy + cardH / 2 - 10, 58, () -> {
                target = name;
                popupTarget = name;
                rebuildWidgets();
            });
        }
        if (matching.isEmpty()) lines.add("Brak graczy");
        if (matching.size() > perPage) {
            int navRowY = gridY + 3 * (cardH + 8) + 4;
            button("Poprz.", contentX(), navRowY, 45, () -> { if (page > 0) { page--; rebuildWidgets(); } });
            button("Nast.", contentX() + contentW() - 45, navRowY, 45, () -> { if (matching.size() > (page + 1) * perPage) { page++; rebuildWidgets(); } });
        }
    }

    private void popup() {
        row(1, "Bomba", () -> {
            long now = System.currentTimeMillis();
            if (now >= cooldownUntil.getOrDefault(popupTarget, 0L)) {
                strikeSingle(popupTarget);
                cooldownUntil.put(popupTarget, now + 60000);
            }
        });
        row(2, "Przejdź do zakładki Atak", () -> {
            target = popupTarget;
            popupTarget = null;
            tab = 1;
            rebuildWidgets();
        });
        row(3, "Wstecz", () -> { popupTarget = null; rebuildWidgets(); });
    }

    private String gameModeName(GameType gm) {
        return switch (gm) {
            case SURVIVAL -> "Przetrwanie";
            case CREATIVE -> "Kreatywny";
            case ADVENTURE -> "Przygodowy";
            case SPECTATOR -> "Obserwator";
        };
    }

    private void attack() {
        if (target == null) {
            lines.add("Najpierw wybierz gracza w zakładce Gracze");
            return;
        }
        lines.add("Cel: " + target);
        row(1, "Bomba", () -> strikeSingle(target));
        row(2, "Potrójna bomba", () -> strike(target, "Potrójna bomba", 3));
        row(3, "Deszcz bomb", () -> strike(target, "Deszcz bomb", 10));
    }

    private void strikeSingle(String who) { strike(who, "Bomba", 1); }

    private void strike(String who, String type, int count) {
        if (minecraft == null || minecraft.getConnection() == null) return;
        for (int i = 0; count > i; i++) {
            int dx = count == 1 ? 0 : (int) (Math.random() * 7) - 3;
            int dz = count == 1 ? 0 : (int) (Math.random() * 7) - 3;
            minecraft.getConnection().sendCommand("execute at " + who + " run summon tnt ~" + dx
                + " ~8 ~" + dz + " {Fuse:" + Config.fuse + ",explosion_power:" + Config.power + "f}");
        }
        String time = LocalTime.now().format(DateTimeFormatter.ofPattern("HH:mm:ss"));
        Config.history.add(time + " " + type + " -> " + who);
    }

    private int withAlpha(int argb, int pct) {
        int a = (int) (255 * (pct / 100f));
        return (a * 16777216) | (argb & 0x00FFFFFF);
    }

    @Override
    public boolean mouseClicked(double mx, double my, int button) {
        if (super.mouseClicked(mx, my, button)) return true;
        for (Zone z : zones) {
            if (z.hit(mx, my)) { z.action.run(); rebuildWidgets(); return true; }
        }
        return false;
    }

    @Override
    public void renderBackground(GuiGraphics g, int mouseX, int mouseY, float delta) {
        super.renderBackground(g, mouseX, mouseY, delta);
        int accent = ACCENT[Math.floorMod(Config.accent, ACCENT.length)];
        int panelColor = withAlpha(GUI_THEME_TINT[Math.floorMod(Config.guiTheme, GUI_THEME_TINT.length)], Config.opacity);
        int cut = Config.rounded ? 6 : 0;

        g.fill(px1 + cut, py1, px2 - cut, py2, panelColor);
        g.fill(px1, py1 + cut, px2, py2 - cut, panelColor);

        g.fill(px1 + cut, py1, px2 - cut, py1 + 2, accent);
        g.fill(px1 + cut, navY - 2, px2 - cut, navY, accent);
        g.fill(px1, py1 + cut, px1 + 2, py2 - cut, accent);
        g.fill(px2 - 2, py1 + cut, px2, py2 - cut, accent);

        if (tab == 0 && popupTarget == null) {
            for (PlayerCard c : playerCards) {
                g.fill(c.x(), c.y(), c.x() + c.w(), c.y() + c.h(), 0xFF18181E);
                g.fill(c.x(), c.y(), c.x() + c.w(), c.y() + 1, 0xFF2A2A30);
                ResourceLocation skin = c.info().getSkin().texture();
                g.pose().pushPose();
                g.pose().translate(c.x() + 6, c.y() + 6, 0);
                g.pose().scale(2f, 2f, 1f);
                g.blit(RenderType::guiTextured, skin, 0, 0, 8f, 8f, 8, 8, 64, 64);
                g.blit(RenderType::guiTextured, skin, 0, 0, 40f, 8f, 8, 8, 64, 64);
                g.pose().popPose();
                g.drawString(font, c.info().getProfile().getName(), c.x() + 36, c.y() + 8, 0xFFFFFF);
                g.drawString(font, c.extra(), c.x() + 36, c.y() + 20, 0xAAAAAA);
            }
        }
    }

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float delta) {
        super.render(g, mouseX, mouseY, delta);
        int accent = ACCENT[Math.floorMod(Config.accent, ACCENT.length)];
        g.drawString(font, "BOMBA MOD - " + TABS[tab], contentX(), py1 + 10, 0xFFFFFF);

        if (tab == 0) {
            if (!lines.isEmpty()) g.drawString(font, lines.get(0), px2 - 18 - font.width(lines.get(0)), contentY(0) + 4, 0xAAAAAA);
            for (int i = 1; lines.size() > i; i++) g.drawString(font, lines.get(i), contentX(), contentY(0) + 20 + i * 12, 0xFFFFFF);
        } else {
            for (int i = 0; lines.size() > i; i++)
                g.drawString(font, lines.get(i), contentX(), contentY(i), 0xFFFFFF);
        }

        g.drawString(font, SIGNATURE, px1 + 6, py2 + 10, 0xAAAAAA);

        if (tab == 4) {
            int sw = 24, gap = 6, startX = contentX(), y = contentY(0) + 10;
            for (int i = 0; ACCENT.length > i; i++) {
                int x = startX + i * (sw + gap);
                g.fill(x, y, x + sw, y + sw, ACCENT[i]);
                if (i == Config.accent) {
                    g.fill(x - 2, y - 2, x + sw + 2, y, accent);
                    g.fill(x - 2, y + sw, x + sw + 2, y + sw + 2, accent);
                }
            }
            int cardY = y + sw + 28;
            int cardW = (contentW() - 20) / 3, cardH = 46;
            for (int i = 0; GUI_THEME_NAMES.length > i; i++) {
                int x = startX + i * (cardW + 10);
                boolean sel = i == Config.guiTheme;
                g.fill(x, cardY, x + cardW, cardY + cardH, sel ? 0xFF222228 : 0xFF18181C);
                if (sel) {
                    g.fill(x, cardY, x + cardW, cardY + 2, accent);
                    g.fill(x, cardY + cardH - 2, x + cardW, cardY + cardH, accent);
                    g.fill(x, cardY, x + 2, cardY + cardH, accent);
                    g.fill(x + cardW - 2, cardY, x + cardW, cardY + cardH, accent);
                }
                g.fill(x + 6, cardY + 6, x + 18, cardY + 18, GUI_THEME_TINT[i]);
                g.drawString(font, GUI_THEME_NAMES[i], x + 6, cardY + 24, 0xFFFFFF);
            }
        }

        if (tab == 5 && hasMap) {
            g.fill(mapX, mapY, mapX + mapW, mapY + mapH, 0xFF1A1A1E);
            int cs = 16;
            g.fill(mapX, mapY, mapX + cs, mapY + cs, Config.notifCorner == 0 ? accent : 0xFF444448);
            g.fill(mapX + mapW - cs, mapY, mapX + mapW, mapY + cs, Config.notifCorner == 1 ? accent : 0xFF444448);
            g.fill(mapX, mapY + mapH - cs, mapX + cs, mapY + mapH, Config.notifCorner == 2 ? accent : 0xFF444448);
            g.fill(mapX + mapW - cs, mapY + mapH - cs, mapX + mapW, mapY + mapH, Config.notifCorner == 3 ? accent : 0xFF444448);
        }

        if (tab == 0 && popupTarget != null && minecraft != null && minecraft.getConnection() != null) {
            PlayerInfo info = minecraft.getConnection().getPlayerInfo(popupTarget);
            int cx = contentX() + contentW() / 2, cy = contentY(0) - 4;
            if (info != null) {
                ResourceLocation skin = info.getSkin().texture();
                g.pose().pushPose();
                g.pose().translate(cx - 16, cy - 10, 0);
                g.pose().scale(2f, 2f, 1f);
                g.blit(RenderType::guiTextured, skin, 0, 0, 8f, 8f, 8, 8, 64, 64);
                g.blit(RenderType::guiTextured, skin, 0, 0, 40f, 8f, 8, 8, 64, 64);
                g.pose().popPose();
            }
            g.drawCenteredString(font, popupTarget, cx, cy + 24, 0xFFFFFF);
            g.drawCenteredString(font, "Wybierz akcję", cx, cy + 36, 0xAAAAAA);
            long rem = cooldownUntil.getOrDefault(popupTarget, 0L) - System.currentTimeMillis();
            if (rem > 0) {
                g.drawCenteredString(font, "Atak na " + (rem / 1000 + 1) + " s", cx, cy + 94, 0xFF8888);
            }
        }
    }

    @Override
    public boolean isPauseScreen() { return false; }
}
