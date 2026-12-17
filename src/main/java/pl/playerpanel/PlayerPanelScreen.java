package pl.playerpanel;

import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.PlayerSkinDrawer;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.widget.ButtonWidget;
import net.minecraft.client.network.ClientPlayNetworkHandler;
import net.minecraft.client.network.PlayerListEntry;
import net.minecraft.entity.EquipmentSlot;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;
import net.minecraft.world.GameMode;

import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.UUID;

public class PlayerPanelScreen extends Screen {
    private static final int LIST_W = 160;
    private static final int ROW_H = 26;
    private static final int PAD = 12;

    private static final int COL_PANEL = 0xB4101018;
    private static final int COL_ROW_HOVER = 0x22FFFFFF;
    private static final int COL_ROW_SEL = 0x445B8CFF;
    private static final int COL_ACCENT = 0xFF5B8CFF;
    private static final int COL_TEXT = 0xFFFFFFFF;
    private static final int COL_DIM = 0xFFA0A4B0;
    private static final int COL_SLOT = 0x26FFFFFF;
    private static final int COL_DIVIDER = 0x26FFFFFF;

    private List<PlayerListEntry> entries = List.of();
    private UUID selected;
    private int scroll = 0;

    private int panelW, detailW, panelX, panelY, panelH, listX, listY, listH, detailX, detailY;

    public PlayerPanelScreen() {
        super(Text.literal("Panel graczy"));
    }

    /** Lista graczy z taba, bez nicków zaczynających się od "!". */
    private List<PlayerListEntry> fetch() {
        if (client == null) return List.of();
        ClientPlayNetworkHandler handler = client.getNetworkHandler();
        if (handler == null) return List.of();
        return handler.getPlayerList().stream()
                .filter(e -> !e.getProfile().name().startsWith("!"))
                .sorted(Comparator.comparing(e -> e.getProfile().name().toLowerCase(Locale.ROOT)))
                .toList();
    }

    private int visibleRows() {
        return Math.max(1, listH / ROW_H);
    }

    @Override
    protected void init() {
        entries = fetch();

        panelW = Math.min(460, width - 16);
        panelX = (width - panelW) / 2;
        panelY = 10;
        panelH = height - 20;
        listX = panelX + PAD;
        listY = panelY + 38;
        listH = panelH - 38 - PAD;
        detailX = panelX + PAD + LIST_W + PAD + 1 + PAD;
        detailY = panelY + 38;
        detailW = panelX + panelW - PAD - detailX;

        int maxScroll = Math.max(0, entries.size() - visibleRows());
        scroll = Math.max(0, Math.min(scroll, maxScroll));

        // Niewidzialne przyciski – tylko łapią kliknięcia, rysowaniem zajmujemy się sami.
        for (int i = 0; i < visibleRows(); i++) {
            int idx = scroll + i;
            if (idx >= entries.size()) break;
            UUID id = entries.get(idx).getProfile().id();
            ButtonWidget b = ButtonWidget.builder(Text.empty(), btn -> selected = id)
                    .dimensions(listX, listY + i * ROW_H, LIST_W, ROW_H - 2).build();
            b.setAlpha(0f);
            addDrawableChild(b);
        }
    }

    @Override
    public void tick() {
        List<PlayerListEntry> now = fetch();
        if (now.size() != entries.size()) {
            clearAndInit();
            return;
        }
        for (int i = 0; i < now.size(); i++) {
            if (!now.get(i).getProfile().id().equals(entries.get(i).getProfile().id())) {
                clearAndInit();
                return;
            }
        }
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double horizontalAmount, double verticalAmount) {
        if (mouseX >= listX && mouseX <= listX + LIST_W) {
            int maxScroll = Math.max(0, entries.size() - visibleRows());
            int newScroll = Math.max(0, Math.min(maxScroll, scroll - (int) Math.signum(verticalAmount)));
            if (newScroll != scroll) {
                scroll = newScroll;
                clearAndInit();
            }
            return true;
        }
        return super.mouseScrolled(mouseX, mouseY, horizontalAmount, verticalAmount);
    }

    @Override
    public boolean shouldPause() {
        return false;
    }

    /** Bez rozmycia – tylko lekkie przyciemnienie, żeby było widać świat. */
    @Override
    public void renderBackground(DrawContext context, int mouseX, int mouseY, float delta) {
        context.fill(0, 0, width, height, 0x44000000);
    }

    private static void rounded(DrawContext c, int x1, int y1, int x2, int y2, int r, int color) {
        if (x2 <= x1 || y2 <= y1) return;
        r = Math.max(0, Math.min(r, Math.min((x2 - x1) / 2, (y2 - y1) / 2)));
        if (r == 0) {
            c.fill(x1, y1, x2, y2, color);
            return;
        }
        c.fill(x1, y1 + r, x2, y2 - r, color);
        for (int i = 0; i < r; i++) {
            double dy = r - i - 0.5;
            int inset = r - (int) Math.round(Math.sqrt(r * r - dy * dy));
            c.fill(x1 + inset, y1 + i, x2 - inset, y1 + i + 1, color);
            c.fill(x1 + inset, y2 - i - 1, x2 - inset, y2 - i, color);
        }
    }

    @Override
    public void render(DrawContext context, int mouseX, int mouseY, float delta) {
        super.render(context, mouseX, mouseY, delta);

        // panel
        rounded(context, panelX, panelY, panelX + panelW, panelY + panelH, 10, COL_PANEL);

        // nagłówek
        context.fill(panelX + PAD, panelY + 12, panelX + PAD + 3, panelY + 26, COL_ACCENT);
        context.drawTextWithShadow(textRenderer, Text.literal("Panel graczy").formatted(Formatting.BOLD), panelX + PAD + 8, panelY + 15, COL_TEXT);
        Text count = Text.literal(entries.size() + " online");
        context.drawTextWithShadow(textRenderer, count, panelX + panelW - PAD - textRenderer.getWidth(count), panelY + 15, COL_DIM);

        // lista
        for (int i = 0; i < visibleRows(); i++) {
            int idx = scroll + i;
            if (idx >= entries.size()) break;
            PlayerListEntry e = entries.get(idx);
            int ry = listY + i * ROW_H;
            boolean isSel = e.getProfile().id().equals(selected);
            boolean hover = mouseX >= listX && mouseX < listX + LIST_W && mouseY >= ry && mouseY < ry + ROW_H - 2;
            if (isSel) {
                rounded(context, listX, ry, listX + LIST_W, ry + ROW_H - 2, 6, COL_ROW_SEL);
            } else if (hover) {
                rounded(context, listX, ry, listX + LIST_W, ry + ROW_H - 2, 6, COL_ROW_HOVER);
            }
            PlayerSkinDrawer.draw(context, e.getSkinTextures(), listX + 5, ry + 3, 16);
            String name = e.getProfile().name();
            context.drawTextWithShadow(textRenderer, Text.literal(name), listX + 27, ry + 7, isSel ? COL_TEXT : 0xFFD8DAE2);
        }

        // pasek przewijania
        int total = entries.size();
        if (total > visibleRows()) {
            int trackX = listX + LIST_W + 3;
            int barH = Math.max(12, listH * visibleRows() / total);
            int barY = listY + (listH - barH) * scroll / Math.max(1, total - visibleRows());
            rounded(context, trackX, barY, trackX + 2, barY + barH, 1, 0x66FFFFFF);
        }

        // separator
        context.fill(panelX + PAD + LIST_W + PAD, panelY + 38, panelX + PAD + LIST_W + PAD + 1, panelY + panelH - PAD, COL_DIVIDER);

        ItemStack hovered = ItemStack.EMPTY;
        if (selected != null) {
            hovered = renderDetails(context, mouseX, mouseY);
        } else {
            context.drawTextWithShadow(textRenderer, Text.literal("Wybierz gracza z listy."), detailX, detailY + 4, COL_DIM);
        }

        if (!hovered.isEmpty()) {
            context.drawItemTooltip(textRenderer, hovered, mouseX, mouseY);
        }
    }

    private ItemStack renderDetails(DrawContext context, int mouseX, int mouseY) {
        PlayerListEntry entry = null;
        for (PlayerListEntry e : entries) {
            if (e.getProfile().id().equals(selected)) {
                entry = e;
                break;
            }
        }
        if (entry == null) {
            context.drawTextWithShadow(textRenderer, Text.literal("Gracz wyszedł z serwera."), detailX, detailY + 4, 0xFFFF6B6B);
            return ItemStack.EMPTY;
        }

        int y = detailY;

        // głowa + nick + tryb gry
        PlayerSkinDrawer.draw(context, entry.getSkinTextures(), detailX, y, 28);
        context.drawTextWithShadow(textRenderer, Text.literal(entry.getProfile().name()).formatted(Formatting.BOLD), detailX + 35, y + 3, COL_TEXT);

        GameMode mode = entry.getGameMode();
        Text modeText;
        if (mode == null) {
            modeText = Text.literal("?").formatted(Formatting.GRAY);
        } else {
            Formatting f = switch (mode) {
                case SURVIVAL -> Formatting.GREEN;
                case CREATIVE -> Formatting.AQUA;
                case ADVENTURE -> Formatting.GOLD;
                case SPECTATOR -> Formatting.GRAY;
            };
            modeText = mode.getTranslatableName().copy().formatted(f);
        }
        context.drawTextWithShadow(textRenderer, modeText, detailX + 35, y + 16, COL_TEXT);
        y += 36;

        PlayerEntity player = (client != null && client.world != null) ? client.world.getPlayerByUuid(selected) : null;
        if (player == null) {
            context.drawTextWithShadow(textRenderer, Text.literal("Gracz poza zasięgiem – brak danych."), detailX, y, 0xFFFFB454);
            return ItemStack.EMPTY;
        }

        // serca
        float hp = player.getHealth();
        float max = Math.max(1f, player.getMaxHealth());
        float abs = player.getAbsorptionAmount();
        int bw = detailW;
        Text hearts = Text.literal("\u2665 ").formatted(Formatting.RED)
                .append(Text.literal(String.format(Locale.ROOT, "%.1f / %.1f", hp, max)).formatted(Formatting.WHITE));
        if (abs > 0) {
            hearts = hearts.copy().append(Text.literal(String.format(Locale.ROOT, "  +%.1f", abs)).formatted(Formatting.GOLD));
        }
        context.drawTextWithShadow(textRenderer, hearts, detailX, y, COL_TEXT);
        y += 11;
        rounded(context, detailX, y, detailX + bw, y + 5, 2, 0x33FFFFFF);
        int fw = (int) (bw * Math.max(0f, Math.min(1f, hp / max)));
        if (fw > 0) rounded(context, detailX, y, detailX + fw, y + 5, 2, 0xFFE5484D);
        y += 14;

        // przedmioty w dwóch kolumnach
        int colW = detailW / 2;
        int c1 = detailX;
        int c2 = detailX + colW;
        int rowH = 24;
        ItemStack hovered = ItemStack.EMPTY;
        hovered = slotRow(context, mouseX, mouseY, c1, y, colW - 6, "Główna ręka", player.getMainHandStack(), hovered);
        hovered = slotRow(context, mouseX, mouseY, c2, y, colW - 6, "Druga ręka", player.getOffHandStack(), hovered);
        y += rowH;
        hovered = slotRow(context, mouseX, mouseY, c1, y, colW - 6, "Hełm", player.getEquippedStack(EquipmentSlot.HEAD), hovered);
        hovered = slotRow(context, mouseX, mouseY, c2, y, colW - 6, "Kirys", player.getEquippedStack(EquipmentSlot.CHEST), hovered);
        y += rowH;
        hovered = slotRow(context, mouseX, mouseY, c1, y, colW - 6, "Spodnie", player.getEquippedStack(EquipmentSlot.LEGS), hovered);
        hovered = slotRow(context, mouseX, mouseY, c2, y, colW - 6, "Buty", player.getEquippedStack(EquipmentSlot.FEET), hovered);
        return hovered;
    }

    private ItemStack slotRow(DrawContext context, int mouseX, int mouseY, int x, int y, int w, String label, ItemStack stack, ItemStack currentHover) {
        rounded(context, x - 2, y - 2, x + 18, y + 18, 4, COL_SLOT);

        if (!stack.isEmpty()) {
            context.drawItem(stack, x, y);
            context.drawStackOverlay(textRenderer, stack, x, y);
        }

        int tw = Math.max(10, w - 26);
        context.drawTextWithShadow(textRenderer, Text.literal(label), x + 24, y, COL_DIM);
        String name = stack.isEmpty() ? "—" : textRenderer.trimToWidth(stack.getName().getString(), tw);
        context.drawTextWithShadow(textRenderer, Text.literal(name), x + 24, y + 9, stack.isEmpty() ? 0xFF5E6270 : COL_TEXT);

        if (!stack.isEmpty() && mouseX >= x && mouseX < x + 16 && mouseY >= y && mouseY < y + 16) {
            return stack;
        }
        return currentHover;
    }
}
