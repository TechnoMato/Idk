package dev.technomato.redclient;

import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.input.KeyInput;
import net.minecraft.text.Text;
import org.lwjgl.glfw.GLFW;

public final class RedClientAuthScreen extends Screen {
    private static final int RED = 0xFFE50914;
    private static final int BG = 0xFF101012;
    private static final int WHITE = 0xFFF2F2F4;
    private static final int MUTED = 0xFF8A8A91;

    private final String username;
    private final boolean permitted;

    public RedClientAuthScreen(String username) {
        super(Text.literal("RedClient Authorization"));
        this.username = username == null ? "" : username;
        this.permitted = this.username.equals("TechnoMato") || this.username.equals("RetiredNitwit");
    }

    @Override
    public void render(DrawContext context, int mouseX, int mouseY, float delta) {
        context.fill(0, 0, width, height, BG);
        int boxW = Math.min(360, width - 32);
        int boxH = 150;
        int x = (width - boxW) / 2;
        int y = (height - boxH) / 2;
        context.fill(x, y, x + boxW, y + boxH, 0xFF19191C);
        context.fill(x, y, x + 3, y + boxH, RED);

        context.drawCenteredTextWithShadow(textRenderer, Text.literal("REDCLIENT AUTH"),
                width / 2, y + 20, RED);
        context.drawCenteredTextWithShadow(textRenderer, Text.literal("username: " + username),
                width / 2, y + 54, WHITE);

        if (permitted) {
            context.drawCenteredTextWithShadow(textRenderer, Text.literal("access granted"),
                    width / 2, y + 78, 0xFF75D18A);
            context.drawCenteredTextWithShadow(textRenderer, Text.literal("press enter to continue"),
                    width / 2, y + 105, MUTED);
        } else {
            context.drawCenteredTextWithShadow(textRenderer, Text.literal("you have no permission to use this client"),
                    width / 2, y + 78, RED);
            context.drawCenteredTextWithShadow(textRenderer, Text.literal("press escape to close"),
                    width / 2, y + 105, MUTED);
        }
        super.render(context, mouseX, mouseY, delta);
    }

    @Override
    public boolean keyPressed(KeyInput input) {
        int keyCode = input.key();
        if (permitted && keyCode == GLFW.GLFW_KEY_ENTER) {
            client.setScreen(new RedClientScreen());
            return true;
        }
        if (!permitted && keyCode == GLFW.GLFW_KEY_ESCAPE) {
            close();
            return true;
        }
        return super.keyPressed(input);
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
