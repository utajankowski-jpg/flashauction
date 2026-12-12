package de.meinechickens.flashauction;

import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gl.RenderPipelines;
import net.minecraft.text.OrderedText;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;
import net.minecraft.util.Identifier;

import java.time.Instant;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Map;

/** Das gelbe Auktionsmenue. */
public class AuctionScreen extends Screen {

    private static final Identifier NUGGET = Identifier.of("flashauction", "textures/gui/nugget.png");
    private static final DateTimeFormatter TIME =
            DateTimeFormatter.ofPattern("HH:mm:ss").withZone(ZoneId.systemDefault());

    private static final int PANEL = 0xFFFFE066;
    private static final int BORDER = 0xFFB8860B;
    private static final int ROW = 0xFFFFD43B;
    private static final int LEADER = 0xFFFFB300;
    private static final int TEXT = 0xFF2B1F00;

    public AuctionScreen() {
        super(Text.literal("Auktion"));
    }

    @Override
    public boolean shouldPause() {
        return false;
    }

    @Override
    public void render(DrawContext ctx, int mouseX, int mouseY, float delta) {
        super.render(ctx, mouseX, mouseY, delta);

        int w = 340, h = 250;
        int x = (width - w) / 2, y = (height - h) / 2;
        ctx.fill(x - 2, y - 2, x + w + 2, y + h + 2, BORDER);
        ctx.fill(x, y, x + w, y + h, PANEL);

        // Label + Nugget-Bild darunter
        Text label = Text.literal("Made by Meinechickens").formatted(Formatting.BOLD);
        ctx.drawText(textRenderer, label, x + (w - textRenderer.getWidth(label)) / 2, y + 6, TEXT, false);
        ctx.drawTexture(RenderPipelines.GUI_TEXTURED, NUGGET, x + (w - 48) / 2, y + 18, 0f, 0f, 48, 48, 48, 48);

        int top = y + 72;

        if (!AuctionState.exists) {
            drawCentered(ctx, "Keine Auktion aktiv.", x + w / 2, top + 20);
            drawCentered(ctx, "Starten mit: /fa start <minuten>", x + w / 2, top + 34);
            drawCentered(ctx, "(Item vorher in die Hand nehmen)", x + w / 2, top + 48);
            return;
        }

        // ----- linke Spalte: Preis + Infos -----
        int lx = x + 12, lw = 92;
        if (!AuctionState.item.isEmpty()) {
            ctx.getMatrices().pushMatrix();
            ctx.getMatrices().translate(lx + (lw - 32) / 2f, top + 4);
            ctx.getMatrices().scale(2f, 2f);
            ctx.drawItem(AuctionState.item, 0, 0);
            ctx.getMatrices().popMatrix();
        }
        int ty = top + 42;
        List<OrderedText> lines = textRenderer.wrapLines(Text.literal(AuctionState.title), lw);
        for (int i = 0; i < Math.min(3, lines.size()); i++) {
            ctx.drawText(textRenderer, lines.get(i), lx, ty, TEXT, false);
            ty += 10;
        }
        ty += 6;
        String status;
        if (AuctionState.active) {
            long left = Math.max(0, (AuctionState.end - System.currentTimeMillis()) / 1000);
            status = String.format("Rest: %d:%02d", left / 60, left % 60);
        } else {
            status = "Beendet";
        }
        ctx.drawText(textRenderer, status, lx, ty, TEXT, false);
        ctx.drawText(textRenderer, "Zahler: " + AuctionState.totals.size(), lx, ty + 11, TEXT, false);
        ctx.drawText(textRenderer, "Summe: " + AuctionState.fmt(AuctionState.sum()), lx, ty + 22, TEXT, false);
        if (!AuctionState.active) {
            String win = AuctionState.winnerName == null ? "kein Gewinner" : "Sieger: " + AuctionState.winnerName;
            ctx.drawText(textRenderer, win, lx, ty + 33, TEXT, false);
        }

        // ----- rechte Spalte: Rangliste -----
        int rx = x + 112, rw = w - 124;
        ctx.drawText(textRenderer, Text.literal("Rangliste").formatted(Formatting.BOLD), rx, top, TEXT, false);
        List<Map.Entry<String, Long>> rank = AuctionState.ranking();
        int ry = top + 12;
        if (rank.isEmpty()) {
            ctx.drawText(textRenderer, "Noch keine Zahlungen.", rx, ry + 2, TEXT, false);
        }
        for (int i = 0; i < Math.min(7, rank.size()); i++) {
            Map.Entry<String, Long> e = rank.get(i);
            ctx.fill(rx - 2, ry - 1, rx + rw, ry + 10, i == 0 ? LEADER : ROW);
            String name = "#" + (i + 1) + " " + AuctionState.nameOf(e.getKey());
            String amount = AuctionState.fmt(e.getValue());
            Text nameText = i == 0 ? Text.literal(name).formatted(Formatting.BOLD) : Text.literal(name);
            ctx.drawText(textRenderer, nameText, rx, ry, TEXT, false);
            ctx.drawText(textRenderer, amount, rx + rw - 4 - textRenderer.getWidth(amount), ry, TEXT, false);
            ry += 12;
        }

        // ----- letzte Zahlungen (wer / wann / wie viel) -----
        int hy = top + 12 + 7 * 12 + 6;
        ctx.drawText(textRenderer, Text.literal("Letzte Zahlungen").formatted(Formatting.BOLD), rx, hy, TEXT, false);
        List<AuctionState.Payment> hist = AuctionState.history;
        int shown = 0;
        for (int i = hist.size() - 1; i >= 0 && shown < 4; i--, shown++) {
            AuctionState.Payment p = hist.get(i);
            int py = hy + 12 + shown * 11;
            ctx.drawText(textRenderer, TIME.format(Instant.ofEpochMilli(p.time)) + "  " + p.name, rx, py, TEXT, false);
            String amt = (p.amount > 0 ? "+" : "") + AuctionState.fmt(p.amount);
            ctx.drawText(textRenderer, amt, rx + rw - 4 - textRenderer.getWidth(amt), py, TEXT, false);
        }
    }

    private void drawCentered(DrawContext ctx, String s, int cx, int y) {
        ctx.drawText(textRenderer, s, cx - textRenderer.getWidth(s) / 2, y, TEXT, false);
    }
}
