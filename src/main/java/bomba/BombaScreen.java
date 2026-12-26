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
