package pl.playerpanel;

import net.minecraft.client.gui.DrawContext;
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
    private static final int PANEL_W = 420;
    private static final int LIST_W = 140;
    private static final int ROW_H = 20;
    private static final int WHITE = 0xFFFFFFFF;
    private static final int GRAY = 0xFFAAAAAA;

    private List<PlayerListEntry> entries = List.of();
    private UUID selected;
    private int scroll = 0;

    private int panelX, panelY, panelH, listX, listY, listH, detailX, detailY;

    public PlayerPanelScreen() {
        super(Text.literal("Panel graczy"));
    }

    private List<PlayerListEntry> fetch() {
        if (client == null) return List.of();
        ClientPlayNetworkHandler handler = client.getNetworkHandler();
        if (handler == null) return List.of();
        return handler.getPlayerList().stream()
                .sorted(Comparator.comparing(e -> e.getProfile().name().toLowerCase(Locale.ROOT)))
                .toList();
    }

    @Override
    protected void init() {
        entries = fetch();

        panelX = (width - PANEL_W) / 2;
        panelY = 24;
        panelH = height - 48;
        listX = panelX + 8;
        listY = panelY + 24;
        listH = panelH - 32;
        detailX = panelX + LIST_W + 20;
        detailY = panelY + 24;

        int visibleRows = Math.max(1, listH / ROW_H);
        int maxScroll = Math.max(0, entries.size() - visibleRows);
        scroll = Math.max(0, Math.min(scroll, maxScroll));

        for (int i = 0; i < visibleRows; i++) {
            int idx = scroll + i;
            if (idx >= entries.size()) break;
            PlayerListEntry entry = entries.get(idx);
            UUID id = entry.getProfile().id();
            String name = entry.getProfile().name();
            Text label = id.equals(selected)
                    ? Text.literal("> " + name).formatted(Formatting.YELLOW)
                    : Text.literal(name);
            addDrawableChild(ButtonWidget.builder(label, b -> {
                selected = id;
                clearAndInit();
            }).dimensions(listX, listY + i * ROW_H, LIST_W, ROW_H - 2).build());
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
            int visibleRows = Math.max(1, listH / ROW_H);
            int maxScroll = Math.max(0, entries.size() - visibleRows);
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

    @Override
    public void render(DrawContext context, int mouseX, int mouseY, float delta) {
        super.render(context, mouseX, mouseY, delta);

        // tło panelu
        context.fill(panelX, panelY, panelX + PANEL_W, panelY + panelH, 0xC0101010);
        context.fill(panelX + LIST_W + 14, panelY + 22, panelX + LIST_W + 15, panelY + panelH - 6, 0xFF555555);
        context.drawTextWithShadow(textRenderer, Text.literal("Gracze (" + entries.size() + ")"), panelX + 8, panelY + 8, WHITE);

        // przyciski były narysowane przez super.render pod tłem – narysuj je jeszcze raz na wierzchu
        for (var child : children()) {
            if (child instanceof ButtonWidget bw) {
                bw.render(context, mouseX, mouseY, delta);
            }
        }

        ItemStack hovered = ItemStack.EMPTY;
        if (selected != null) {
            hovered = renderDetails(context, mouseX, mouseY);
        } else {
            context.drawTextWithShadow(textRenderer, Text.literal("Kliknij nick gracza, aby zobaczyć szczegóły."), detailX, detailY, GRAY);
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
            context.drawTextWithShadow(textRenderer, Text.literal("Gracz wyszedł z serwera."), detailX, detailY, 0xFFFF5555);
            return ItemStack.EMPTY;
        }

        int y = detailY;
        context.drawTextWithShadow(textRenderer, Text.literal(entry.getProfile().name()).formatted(Formatting.BOLD), detailX, y, WHITE);
        y += 16;

        // tryb gry (z listy graczy, dostępny dla wszystkich)
        GameMode mode = entry.getGameMode();
        Text modeText = mode == null ? Text.literal("?") : mode.getTranslatableName();
        context.drawTextWithShadow(textRenderer, Text.literal("Tryb gry: ").append(modeText), detailX, y, WHITE);
        y += 14;

        // reszta wymaga załadowanego gracza (w zasięgu renderowania)
        PlayerEntity player = (client != null && client.world != null) ? client.world.getPlayerByUuid(selected) : null;
        if (player == null) {
            context.drawTextWithShadow(textRenderer, Text.literal("Gracz poza zasięgiem – brak danych o sercach i ekwipunku."), detailX, y, 0xFFFFAA00);
            return ItemStack.EMPTY;
        }

        float hp = player.getHealth();
        float max = player.getMaxHealth();
        float abs = player.getAbsorptionAmount();
        Text hearts = Text.literal("\u2665 ").formatted(Formatting.RED)
                .append(Text.literal(String.format(Locale.ROOT, "%.1f / %.1f", hp, max)).formatted(Formatting.WHITE));
        if (abs > 0) {
            hearts = hearts.copy().append(Text.literal(String.format(Locale.ROOT, "  +%.1f", abs)).formatted(Formatting.GOLD));
        }
        context.drawTextWithShadow(textRenderer, hearts, detailX, y, WHITE);
        y += 20;

        ItemStack hovered = ItemStack.EMPTY;
        hovered = slotRow(context, mouseX, mouseY, y, "Główna ręka", player.getMainHandStack(), hovered);
        y += 22;
        hovered = slotRow(context, mouseX, mouseY, y, "Druga ręka", player.getOffHandStack(), hovered);
        y += 28;
        hovered = slotRow(context, mouseX, mouseY, y, "Hełm", player.getEquippedStack(EquipmentSlot.HEAD), hovered);
        y += 22;
        hovered = slotRow(context, mouseX, mouseY, y, "Kirys", player.getEquippedStack(EquipmentSlot.CHEST), hovered);
        y += 22;
        hovered = slotRow(context, mouseX, mouseY, y, "Spodnie", player.getEquippedStack(EquipmentSlot.LEGS), hovered);
        y += 22;
        hovered = slotRow(context, mouseX, mouseY, y, "Buty", player.getEquippedStack(EquipmentSlot.FEET), hovered);
        return hovered;
    }

    private ItemStack slotRow(DrawContext context, int mouseX, int mouseY, int y, String label, ItemStack stack, ItemStack currentHover) {
        int x = detailX;
        context.fill(x - 1, y - 1, x + 17, y + 17, 0xFF373737);
        context.fill(x, y, x + 16, y + 16, 0xFF8B8B8B);

        if (!stack.isEmpty()) {
            context.drawItem(stack, x, y);
            context.drawStackOverlay(textRenderer, stack, x, y);
        }

        context.drawTextWithShadow(textRenderer, Text.literal(label), x + 24, y, GRAY);
        Text name = stack.isEmpty() ? Text.literal("—") : stack.getName();
        context.drawTextWithShadow(textRenderer, name, x + 24, y + 9, stack.isEmpty() ? 0xFF666666 : WHITE);

        if (!stack.isEmpty() && mouseX >= x && mouseX < x + 16 && mouseY >= y && mouseY < y + 16) {
            return stack;
        }
        return currentHover;
    }
}
