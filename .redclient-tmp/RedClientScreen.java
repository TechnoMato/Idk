package dev.technomato.redclient;

import net.minecraft.client.gui.Click;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.input.CharInput;
import net.minecraft.client.input.KeyInput;
import net.minecraft.text.Text;
import org.lwjgl.glfw.GLFW;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

public final class RedClientScreen extends Screen {
    private static final int RED = 0xFFE50914;
    private static final int BG = 0xFF101012;
    private static final int PANEL = 0xFF171719;
    private static final int CARD = 0xFF202023;
    private static final int MUTED = 0xFF8A8A91;
    private static final int WHITE = 0xFFF2F2F4;

    private static final List<String> CATEGORIES = List.of(
            "AC Off", "Combat", "Render", "Misc", "Donut", "Movement", "Themes"
    );
    private static final List<String> THEMES = List.of("Red", "Crimson", "Rose", "Monochrome");

    private final Map<String, List<String>> modules = new LinkedHashMap<>();
    private final Map<String, Boolean> enabled = new LinkedHashMap<>();

    private String selectedCategory = "";
    private String search = "";
    private boolean searchFocused;
    private boolean acOffConfirm = false;
    private boolean acOffUnlocked = false;
    private String theme = "Red";

    private int panelX;
    private int panelY;
    private int panelW;
    private int panelH;

    public RedClientScreen() {
        super(Text.literal("RedClient"));
        modules.put("AC Off", List.of(
                ClientModules.TP_KILLAURA,
                ClientModules.CRYSTAL_AURA,
                ClientModules.KILL_AURA,
                ClientModules.FLY,
                ClientModules.SPEED,
                ClientModules.NO_FALL,
                ClientModules.SCAFFOLD
        ));
        modules.put("Combat", List.of(
                "Aim Assist (UI)", "Click Assist (UI)", "Reach Display", "Hit Color",
                ClientModules.AUTO_TOTEM
        ));
        modules.put("Render", List.of("Fullbright (UI)", "Entity Labels", "Particles", "HUD"));
        modules.put("Misc", List.of("Notifications", "Sounds", "Client Theme", "Interface"));
        modules.put("Donut", List.of("Server Info (UI)", "Auction UI (placeholder)", "Stats Display"));
        modules.put("Movement", List.of("Sprint Toggle (UI)", "Motion Display", "Safe Walk (UI)"));
        modules.put("Themes", THEMES);

        modules.values().forEach(list -> list.forEach(name -> enabled.put(name, ClientModules.isEnabled(name))));
        acOffUnlocked = false;
        for (String name : modules.get("AC Off")) {
            if (ClientModules.isEnabled(name)) {
                acOffUnlocked = true;
                break;
            }
        }
    }

    @Override
    public void render(DrawContext context, int mouseX, int mouseY, float delta) {
        context.fill(0, 0, width, height, 0x99000000);
        panelW = Math.min(620, width - 32);
        panelH = Math.min(390, height - 32);
        panelX = (width - panelW) / 2;
        panelY = (height - panelH) / 2;

        int accent = getAccent();
        context.fill(panelX, panelY, panelX + panelW, panelY + panelH, BG);
        context.fill(panelX, panelY, panelX + 4, panelY + panelH, accent);
        context.fill(panelX, panelY, panelX + 132, panelY + panelH, PANEL);

        drawSidebar(context, mouseX, mouseY, accent);
        drawMain(context, mouseX, mouseY, accent);
        super.render(context, mouseX, mouseY, delta);
    }

    private int getAccent() {
        return switch (theme) {
            case "Crimson" -> 0xFFB00020;
            case "Rose" -> 0xFFFF477E;
            case "Monochrome" -> 0xFFE0E0E0;
            default -> RED;
        };
    }

    private void drawSidebar(DrawContext context, int mouseX, int mouseY, int accent) {
        drawText(context, "REDCLIENT", panelX + 18, panelY + 18, accent);
        drawText(context, "1.21.11 / FABRIC", panelX + 18, panelY + 35, MUTED);

        int startY = panelY + 67;
        for (int i = 0; i < CATEGORIES.size(); i++) {
            String category = CATEGORIES.get(i);
            int y = startY + i * 31;
            boolean selected = category.equals(selectedCategory);
            boolean hovered = mouseX >= panelX + 10 && mouseX <= panelX + 122
                    && mouseY >= y && mouseY <= y + 26;

            if (selected) {
                context.fill(panelX + 10, y, panelX + 122, y + 26, 0xFF2A171A);
                context.fill(panelX + 10, y, panelX + 13, y + 26, accent);
            } else if (hovered) {
                context.fill(panelX + 10, y, panelX + 122, y + 26, 0xFF252527);
            }

            drawText(context, category, panelX + 22, y + 8, selected ? WHITE : MUTED);
            drawText(context, selected ? "v" : ">", panelX + 104, y + 8, selected ? accent : MUTED);
        }

        drawText(context, "Theme: " + theme, panelX + 18, panelY + panelH - 34, MUTED);
        drawText(context, "Right Shift • close", panelX + 18, panelY + panelH - 20, MUTED);
    }

    private void drawMain(DrawContext context, int mouseX, int mouseY, int accent) {
        int mainX = panelX + 152;
        int mainRight = panelX + panelW - 20;
        drawText(context, selectedCategory.isEmpty() ? "MENU" : selectedCategory.toUpperCase(Locale.ROOT),
                mainX, panelY + 20, WHITE);
        drawText(context, "dropdown interface / client modules", mainX, panelY + 38, MUTED);

        int searchY = panelY + 58;
        context.fill(mainX, searchY, mainRight, searchY + 27, CARD);
        drawText(context, searchFocused ? "> " + search + "_" : "Search...", mainX + 9,
                searchY + 9, searchFocused ? WHITE : MUTED);

        if ("AC Off".equals(selectedCategory) && !acOffUnlocked) {
            drawText(context, "AC Off menu is locked behind confirmation.", mainX + 4, panelY + 105, MUTED);
            drawText(context, "Press and hold the confirmation bar below.", mainX + 4, panelY + 124, WHITE);
            int barY = panelY + 155;
            context.fill(mainX, barY, mainRight, barY + 24, 0xFF343438);
            context.fill(mainX, barY, mainX + (acOffConfirm ? mainRight - mainX : 5), barY + 24, accent);
            drawText(context, acOffConfirm ? "CONFIRMING..." : "SWIPE / HOLD TO CONFIRM",
                    mainX + 12, barY + 8, WHITE);
            drawText(context, "AC Off modules can move your character. Use only where allowed.",
                    mainX + 4, barY + 194, MUTED);
            drawText(context, "RedClient • dropdown GUI", mainX, panelY + panelH - 22, MUTED);
            return;
        }

        List<String> visible = modules.getOrDefault(selectedCategory, List.of()).stream()
                .filter(name -> name.toLowerCase(Locale.ROOT).contains(search.toLowerCase(Locale.ROOT)))
                .toList();

        int contentY = panelY + 98;
        int cardW = mainRight - mainX;
        int cardH = 30;
        int gapY = 6;
        for (int i = 0; i < visible.size(); i++) {
            String name = visible.get(i);
            int x = mainX;
            int y = contentY + i * (cardH + gapY);
            boolean active = isActive(name);
            boolean hovered = mouseX >= x && mouseX <= x + cardW
                    && mouseY >= y && mouseY <= y + cardH;

            context.fill(x, y, x + cardW, y + cardH, hovered ? 0xFF29292D : CARD);
            context.fill(x, y, x + 2, y + cardH, active ? accent : 0xFF39393D);
            drawText(context, name, x + 10, y + 10, WHITE);

            if ("Themes".equals(selectedCategory)) {
                drawText(context, name.equals(theme) ? "SELECTED" : "APPLY",
                        x + cardW - 65, y + 10, name.equals(theme) ? accent : MUTED);
            } else {
                drawText(context, active ? "ON" : "OFF", x + cardW - 31, y + 10, active ? accent : MUTED);
            }
        }

        if (visible.isEmpty()) drawText(context, "No entries found", mainX + 2, contentY + 12, MUTED);
        drawText(context, "RedClient • dropdown GUI", mainX, panelY + panelH - 22, MUTED);
        drawText(context, "ACTIVE", mainRight - 42, panelY + panelH - 22, accent);
    }

    private boolean isActive(String name) {
        if (ClientModules.hasModule(name)) return ClientModules.isEnabled(name);
        return enabled.getOrDefault(name, false);
    }

    private void drawText(DrawContext context, String text, int x, int y, int color) {
        context.drawText(textRenderer, Text.literal(text), x, y, color, false);
    }

    @Override
    public boolean mouseClicked(Click click, boolean doubled) {
        if (click.button() != 0) return super.mouseClicked(click, doubled);

        double mouseX = click.x();
        double mouseY = click.y();
        int startY = panelY + 67;
        for (int i = 0; i < CATEGORIES.size(); i++) {
            int y = startY + i * 31;
            if (mouseX >= panelX + 10 && mouseX <= panelX + 122
                    && mouseY >= y && mouseY <= y + 26) {
                String category = CATEGORIES.get(i);
                selectedCategory = selectedCategory.equals(category) ? "" : category;
                search = "";
                searchFocused = false;
                acOffConfirm = false;
                return true;
            }
        }

        int mainX = panelX + 152;
        int mainRight = panelX + panelW - 20;
        int searchY = panelY + 58;
        if (mouseX >= mainX && mouseX <= mainRight && mouseY >= searchY && mouseY <= searchY + 27) {
            searchFocused = true;
            return true;
        }

        if ("AC Off".equals(selectedCategory) && !acOffUnlocked) {
            int barY = panelY + 155;
            if (mouseX >= mainX && mouseX <= mainRight && mouseY >= barY && mouseY <= barY + 24) {
                acOffConfirm = true;
                return true;
            }
        }

        searchFocused = false;
        List<String> visible = modules.getOrDefault(selectedCategory, List.of()).stream()
                .filter(name -> name.toLowerCase(Locale.ROOT).contains(search.toLowerCase(Locale.ROOT)))
                .toList();

        int contentY = panelY + 98;
        int cardW = mainRight - mainX;
        int cardH = 30;
        int gapY = 6;
        for (int i = 0; i < visible.size(); i++) {
            int x = mainX;
            int y = contentY + i * (cardH + gapY);
            if (mouseX >= x && mouseX <= x + cardW && mouseY >= y && mouseY <= y + cardH) {
                String name = visible.get(i);
                if ("Themes".equals(selectedCategory)) {
                    theme = name;
                } else if (ClientModules.hasModule(name)) {
                    ClientModules.toggle(name);
                    enabled.put(name, ClientModules.isEnabled(name));
                } else {
                    enabled.put(name, !enabled.getOrDefault(name, false));
                }
                return true;
            }
        }
        return true;
    }

    @Override
    public boolean mouseReleased(Click click) {
        if (click.button() == 0 && acOffConfirm && !acOffUnlocked) {
            double mouseX = click.x();
            double mouseY = click.y();
            int mainX = panelX + 152;
            int mainRight = panelX + panelW - 20;
            int barY = panelY + 155;
            if (mouseX >= mainX && mouseX <= mainRight && mouseY >= barY && mouseY <= barY + 24) {
                acOffUnlocked = true;
            }
            acOffConfirm = false;
            return true;
        }
        return super.mouseReleased(click);
    }

    @Override
    public boolean keyPressed(KeyInput input) {
        int keyCode = input.key();
        if (searchFocused && keyCode == GLFW.GLFW_KEY_BACKSPACE && !search.isEmpty()) {
            search = search.substring(0, search.length() - 1);
            return true;
        }
        if (keyCode == GLFW.GLFW_KEY_ESCAPE) {
            if (searchFocused) searchFocused = false;
            else close();
            return true;
        }
        return super.keyPressed(input);
    }

    @Override
    public boolean charTyped(CharInput input) {
        if (searchFocused && input.isValidChar() && !Character.isISOControl(input.codepoint()) && search.length() < 32) {
            search += Character.toString(input.codepoint());
            return true;
        }
        return super.charTyped(input);
    }

    @Override
    public void close() {
        client.setScreen(null);
    }

    @Override
    public boolean shouldPause() {
        return false;
    }
}
