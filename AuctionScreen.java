package de.meinechickens.flashauction;

import net.minecraft.client.gl.RenderPipelines;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.text.OrderedText;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;
import net.minecraft.util.Identifier;

import java.time.Instant;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Map;

/** Das gelbe, leicht transparente Auktionsmenue - jeder Bereich hat einen Rahmen. */
public class AuctionScreen extends Screen {

    private static final Identifier NUGGET = Identifier.of("flashauction", "textures/gui/nugget.png");
    private static final DateTimeFormatter TIME =
            DateTimeFormatter.ofPattern("HH:mm:ss").withZone(ZoneId.systemDefault());

    // Farben (ARGB). Der Alpha-Wert (erste zwei Stellen) bestimmt die Transparenz: 00 = unsichtbar, FF = voll.
    private static final int PANEL = 0xB8FFE066;       // Hintergrund, leicht transparent
    private static final int BOX = 0x70FFF2A8;         // Kaestchen
    private static final int LEADER = 0xA0FFB300;      // Platz 1
    private static final int SLOT = 0x80FFF9D0;        // Item-Feld
    private static final int BORDER = 0xFF8A6508;      // dunkler Rahmen
    private static final int SHINE = 0xB0FFFFFF;       // heller Innenrand
    private static final int TEXT = 0xFF2B1F00;

    public AuctionScreen() {
        super(Text.literal("Auktion"));
    }

    @Override
    public boolean shouldPause() {
        return false;
    }

    /** Rechteck mit 1-Pixel-Rahmen. */
    private void box(DrawContext ctx, int x1, int y1, int x2, int y2, int fill) {
        ctx.fill(x1, y1, x2, y2, fill);
        ctx.fill(x1, y1, x2, y1 + 1, BORDER);
        ctx.fill(x1, y2 - 1, x2, y2, BORDER);
        ctx.fill(x1, y1, x1 + 1, y2, BORDER);
        ctx.fill(x2 - 1, y1, x2, y2, BORDER);
    }

    /** Wie box, aber mit doppeltem Rahmen (aussen dunkel, innen hell) fuer die grossen Felder. */
    private void fancy(DrawContext ctx, int x1, int y1, int x2, int y2, int fill) {
        box(ctx, x1, y1, x2, y2, fill);
        ctx.fill(x1 + 1, y1 + 1, x2 - 1, y1 + 2, SHINE);
        ctx.fill(x1 + 1, y2 - 2, x2 - 1, y2 - 1, SHINE);
        ctx.fill(x1 + 1, y1 + 1, x1 + 2, y2 - 1, SHINE);
        ctx.fill(x2 - 2, y1 + 1, x2 - 1, y2 - 1, SHINE);
    }

    @Override
    public void render(DrawContext ctx, int mouseX, int mouseY, float delta) {
        super.render(ctx, mouseX, mouseY, delta);

        int w = 360, h = 276;
        int x = (width - w) / 2, y = (height - h) / 2;

        // aeusserer Rahmen (doppelt) und transparenter gelber Hintergrund
        ctx.fill(x - 3, y - 3, x + w + 3, y + h + 3, BORDER);
        fancy(ctx, x - 1, y - 1, x + w + 1, y + h + 1, PANEL);

        // ----- Kopf: Label im Rahmen, darunter das Nugget im Rahmen -----
        Text label = Text.literal("Made by Meinechickens").formatted(Formatting.BOLD);
        int lw = textRenderer.getWidth(label);
        int lx1 = x + (w - lw) / 2 - 8;
        box(ctx, lx1, y + 9, lx1 + lw + 16, y + 23, BOX);
        ctx.drawText(textRenderer, label, lx1 + 8, y + 12, TEXT, false);

        int nx = x + (w - 56) / 2;
        fancy(ctx, nx, y + 28, nx + 56, y + 84, SLOT);
        ctx.drawTexture(RenderPipelines.GUI_TEXTURED, NUGGET, nx + 4, y + 32, 0f, 0f, 48, 48, 48, 48);

        int top = y + 92;

        if (!AuctionState.exists) {
            int bx1 = x + 40, bx2 = x + w - 40;
            box(ctx, bx1, top + 10, bx2, top + 74, BOX);
            drawCentered(ctx, "Keine Auktion aktiv.", x + w / 2, top + 20);
            drawCentered(ctx, "Starten mit: /fa start <minuten>", x + w / 2, top + 38);
            drawCentered(ctx, "(Item vorher in die Hand nehmen)", x + w / 2, top + 52);
            return;
        }

        // ----- linke Spalte: Item, Titel, Infos -----
        int lcx1 = x + 10, lcx2 = x + 120;
        int lcw = lcx2 - lcx1;

        // grosses Item (3-fach) in quadratischem Rahmen
        int slotX = lcx1 + (lcw - 64) / 2;
        fancy(ctx, slotX, top, slotX + 64, top + 64, SLOT);
        if (!AuctionState.item.isEmpty()) {
            ctx.getMatrices().pushMatrix();
            ctx.getMatrices().translate(slotX + 8, top + 8);
            ctx.getMatrices().scale(3f, 3f);
            ctx.drawItem(AuctionState.item, 0, 0);
            ctx.getMatrices().popMatrix();
        } else {
            drawCentered(ctx, "Kein Item", slotX + 32, top + 28);
        }

        // Titel im Rahmen
        int ty = top + 70;
        List<OrderedText> lines = textRenderer.wrapLines(Text.literal(AuctionState.title), lcw - 10);
        int shown = Math.min(3, lines.size());
        box(ctx, lcx1, ty, lcx2, ty + shown * 10 + 8, BOX);
        for (int i = 0; i < shown; i++) {
            ctx.drawText(textRenderer, lines.get(i), lcx1 + 5, ty + 4 + i * 10, TEXT, false);
        }

        // Infos im Rahmen
        int iy = ty + shown * 10 + 14;
        String status;
        if (AuctionState.active) {
            long left = Math.max(0, (AuctionState.end - System.currentTimeMillis()) / 1000);
            status = String.format("Rest: %d:%02d", left / 60, left % 60);
        } else {
            status = "Beendet";
        }
        int infoLines = AuctionState.active ? 3 : 4;
        box(ctx, lcx1, iy, lcx2, iy + infoLines * 11 + 6, BOX);
        ctx.drawText(textRenderer, status, lcx1 + 5, iy + 4, TEXT, false);
        ctx.drawText(textRenderer, "Zahler: " + AuctionState.totals.size(), lcx1 + 5, iy + 15, TEXT, false);
        ctx.drawText(textRenderer, "Summe: " + AuctionState.fmt(AuctionState.sum()), lcx1 + 5, iy + 26, TEXT, false);
        if (!AuctionState.active) {
            String win = AuctionState.winnerName == null ? "kein Gewinner" : "Sieger: " + AuctionState.winnerName;
            ctx.drawText(textRenderer, textRenderer.trimToWidth(win, lcw - 10), lcx1 + 5, iy + 37, TEXT, false);
        }

        // ----- rechte Spalte: Rangliste -----
        int rx1 = x + 130, rx2 = x + w - 10;
        int rw = rx2 - rx1;
        box(ctx, rx1, top, rx2, top + 14, BOX);
        ctx.drawText(textRenderer, Text.literal("Rangliste").formatted(Formatting.BOLD), rx1 + 5, top + 3, TEXT, false);

        List<Map.Entry<String, Long>> rank = AuctionState.ranking();
        int ry = top + 18;
        if (rank.isEmpty()) {
            box(ctx, rx1, ry, rx2, ry + 14, BOX);
            ctx.drawText(textRenderer, "Noch keine Zahlungen.", rx1 + 5, ry + 3, TEXT, false);
        }
        for (int i = 0; i < Math.min(6, rank.size()); i++) {
            Map.Entry<String, Long> e = rank.get(i);
            box(ctx, rx1, ry, rx2, ry + 13, i == 0 ? LEADER : BOX);
            String name = "#" + (i + 1) + " " + AuctionState.nameOf(e.getKey());
            String amount = AuctionState.fmt(e.getValue());
            Text nameText = i == 0 ? Text.literal(name).formatted(Formatting.BOLD) : Text.literal(name);
            ctx.drawText(textRenderer, nameText, rx1 + 5, ry + 3, TEXT, false);
            ctx.drawText(textRenderer, amount, rx2 - 5 - textRenderer.getWidth(amount), ry + 3, TEXT, false);
            ry += 15;
        }

        // ----- letzte Zahlungen (wer / wann / wie viel) -----
        int hy = top + 18 + 6 * 15 + 4;
        box(ctx, rx1, hy, rx2, hy + 14, BOX);
        ctx.drawText(textRenderer, Text.literal("Letzte Zahlungen").formatted(Formatting.BOLD), rx1 + 5, hy + 3, TEXT, false);
        List<AuctionState.Payment> hist = AuctionState.history;
        int count = 0;
        for (int i = hist.size() - 1; i >= 0 && count < 4; i--, count++) {
            AuctionState.Payment p = hist.get(i);
            int py = hy + 18 + count * 15;
            box(ctx, rx1, py, rx2, py + 13, BOX);
            ctx.drawText(textRenderer, TIME.format(Instant.ofEpochMilli(p.time)) + "  " + p.name, rx1 + 5, py + 3, TEXT, false);
            String amt = (p.amount > 0 ? "+" : "") + AuctionState.fmt(p.amount);
            ctx.drawText(textRenderer, amt, rx2 - 5 - textRenderer.getWidth(amt), py + 3, TEXT, false);
        }
    }

    private void drawCentered(DrawContext ctx, String s, int cx, int y) {
        ctx.drawText(textRenderer, s, cx - textRenderer.getWidth(s) / 2, y, TEXT, false);
    }
}
