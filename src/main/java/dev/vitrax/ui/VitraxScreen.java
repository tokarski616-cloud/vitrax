package dev.vitrax.ui;

import dev.vitrax.core.Ease;
import dev.vitrax.modules.Category;
import dev.vitrax.modules.Module;
import dev.vitrax.modules.Modules;
import dev.vitrax.modules.client.SelfDestruct;
import net.minecraft.client.gui.Click;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.input.CharInput;
import net.minecraft.client.input.KeyInput;
import net.minecraft.text.Text;
import org.lwjgl.glfw.GLFW;

/**
 * The Vitrax click-GUI.
 *
 * Layout: an animated left rail with categories, a scrollable module column in
 * the middle, and a settings inspector on the right. Everything is drawn by
 * hand so the panel, spacing and motion stay consistent across platforms.
 */
public class VitraxScreen extends Screen {
    private static final float PANEL_W = 700;
    private static final float PANEL_H = 430;

    private final UiContext ui = new UiContext();
    private Widgets widgets;

    private float openProgress;
    private long lastFrameMs;
    private float deltaMs;

    private Module selected;
    private Category category = Category.COMBAT;
    private float scroll;
    private float targetScroll;

    private boolean listeningKey;
    private Module listeningModule;

    private float railProgress;
    private float inspectorEase = 1f;

    private boolean confirmSelfDestruct;
    private String toast = "";
    private long toastAt;

    public VitraxScreen() {
        super(Text.literal("Vitrax"));
    }

    public void setCategory(Category category) {
        this.category = category;
        this.selected = null;
        this.scroll = 0;
        this.targetScroll = 0;
    }

    @Override
    protected void init() {
        widgets = new Widgets(textRenderer, Modules.theme());
        lastFrameMs = 0;
        if (selected == null && !Modules.byCategory(category).isEmpty()) {
            selected = Modules.byCategory(category).get(0);
        }
    }

    @Override
    public boolean shouldPause() {
        return false;
    }

    @Override
    public void render(DrawContext ctx, int mouseX, int mouseY, float delta) {
        long now = System.currentTimeMillis();
        float frameDelta = lastFrameMs == 0 ? 16f : Math.min(64f, now - lastFrameMs);
        lastFrameMs = now;
        deltaMs = frameDelta;
        openProgress = Ease.approachSnap(openProgress, 1f, 0.60f, frameDelta, 0.001f);
        scroll = Ease.approachSnap(scroll, targetScroll, 0.69f, frameDelta, 0.15f);
        // the rail highlight slides between categories instead of snapping
        railProgress = Ease.approachSnap(railProgress, category.ordinal(), 0.45f, frameDelta, 0.01f);
        inspectorEase = Ease.approachSnap(inspectorEase, 1f, 0.45f, frameDelta, 0.005f);

        ui.beginFrame(mouseX, mouseY, leftHeld(ctx), false, 0, now, frameDelta);

        // ---- panel shell, with an eased pop-in -------------------------------
        float ease = Ease.outBack(openProgress);
        float pw = PANEL_W * (0.94f + 0.06f * ease);
        float ph = PANEL_H * (0.94f + 0.06f * ease);
        float px = (width - pw) / 2f;
        float py = (height - ph) / 2f + (1f - openProgress) * 18f;

        drawBackdrop(ctx);
        if (openProgress < 0.02f) {
            ui.endFrame();
            return;
        }

        Draw.glow(ctx, px + pw / 2f, py + ph / 2f, pw * 0.62f, Modules.theme().accent(Math.round(34 * openProgress)), 0.5f);
        Draw.roundedRect(ctx, px + 2, py + 4, pw, ph, 14f, 0x66000000);
        Draw.roundedRect(ctx, px, py, pw, ph, 14f, Modules.theme().background());
        Draw.roundedOutline(ctx, px + 0.5f, py + 0.5f, pw - 1, ph - 1, 14f, Modules.theme().border(), 1f);

        float railW = 168f * (pw / PANEL_W);
        drawRail(ctx, px, py, ph, railW);
        drawModuleList(ctx, px + railW, py, 236f * (pw / PANEL_W), ph);
        drawInspector(ctx, px + railW + 236f * (pw / PANEL_W), py, pw - railW - 236f * (pw / PANEL_W), ph);
        drawFooter(ctx, px, py + ph, pw);

        if (toast != null && !toast.isEmpty() && now - toastAt < 2600) {
            drawToast(ctx, px + pw / 2f, py + ph + 12);
        }

        ui.endFrame();
    }

    private boolean leftHeld(DrawContext ctx) {
        return GLFW.glfwGetMouseButton(client.getWindow().getHandle(), GLFW.GLFW_MOUSE_BUTTON_LEFT) == GLFW.GLFW_PRESS;
    }

    private void drawBackdrop(DrawContext ctx) {
        int alpha = Math.round(150 * openProgress);
        ctx.fill(0, 0, width, height, (alpha << 24));
        // vignette bands so the panel floats rather than sitting flat on the world
        for (int i = 0; i < 40; i++) {
            float t = i / 40f;
            int a = Math.round(48 * openProgress * (1f - t));
            ctx.fillGradient(0, i * 6, width, i * 6 + 6, (a << 24), 0);
            ctx.fillGradient(0, height - (i + 1) * 6, width, height - i * 6, 0, (a << 24));
        }
    }

    private void drawRail(DrawContext ctx, float px, float py, float ph, float railW) {
        Draw.roundedRect(ctx, px, py, railW, ph, 14f, Modules.theme().surface());
        // mask right corners so the rail meets the content edge cleanly
        ctx.fill((int) (px + railW - 14), (int) py, (int) (px + railW), (int) (py + ph), Modules.theme().surface());
        ctx.fill((int) (px + railW - 1), (int) py + 12, (int) (px + railW), (int) (py + ph - 12), Modules.theme().border());

        // brand
        float time = ui.frameMs * 0.001f;
        Draw.glow(ctx, px + 28, py + 30, 26f, Modules.theme().accent(120), 1f);
        Draw.circle(ctx, px + 28, py + 30, 5.5f, Modules.theme().accent());
        Draw.circle(ctx, px + 28 + (float) Math.cos(time * 1.6) * 10f, py + 30 + (float) Math.sin(time * 1.6) * 10f, 2.2f, Modules.theme().accentAlt());
        Draw.text(ctx, textRenderer, "VITRAX", px + 44, py + 22, Modules.theme().text(), false);
        Draw.text(ctx, textRenderer, "1.21.11  //  " + dev.vitrax.media.NativeLoader.backend().toUpperCase(), px + 44, py + 33, Modules.theme().textDim(), false);

        float ry = py + 62;

        // One highlight that glides between categories: its Y is driven by the
        // eased railProgress, so switching tabs animates instead of snapping.
        float slot = 34f;
        float highlightY = py + 62 + railProgress * slot;
        Draw.roundedRect(ctx, px + 12, highlightY, railW - 24, 30, 8f, Modules.theme().surfaceAlt());
        ctx.fill((int) (px + 12), (int) (highlightY + 7), (int) (px + 14), (int) (highlightY + 23), Modules.theme().accent());
        Draw.glow(ctx, px + 13, highlightY + 15, 16f, Modules.theme().accent(90), 0.9f);

        for (Category c : Category.values()) {
            boolean active = c == category;
            boolean hover = ui.hovered(px + 12, ry, railW - 24, 30);
            if (hover) {
                ui.hotId = "cat." + c.name();
                if (ui.leftDown && !("cat." + c.name()).equals(ui.dragId)) {
                    ui.dragId = "cat." + c.name();
                    setCategory(c);
                }
            }
            if (hover && !active) {
                Draw.roundedRect(ctx, px + 12, ry, railW - 24, 30, 8f,
                        dev.vitrax.core.ColorUtil.withAlpha(Modules.theme().surfaceAlt(), 140));
            }
            int color = active ? Modules.theme().text() : (hover ? Modules.theme().text() : Modules.theme().textDim());
            Draw.text(ctx, textRenderer, c.label, px + 26, ry + 11, color, false);

            int count = Modules.byCategory(c).size();
            long enabled = Modules.byCategory(c).stream().filter(Module::enabled).count();
            Draw.textRight(ctx, textRenderer, enabled + "/" + count, px + railW - 22, ry + 11,
                    active ? Modules.theme().accent() : Modules.theme().textDim(), false);
            ry += 34;
        }

        // media mini card at the bottom of the rail
        drawRailMedia(ctx, px + 12, py + ph - 76, railW - 24);
    }

    private void drawRailMedia(DrawContext ctx, float x, float y, float w) {
        var track = Modules.media() == null ? dev.vitrax.media.MediaService.Track.NONE : Modules.media().current();
        Draw.roundedRect(ctx, x, y, w, 62, 9f, Modules.theme().surfaceAlt());
        if (!track.present()) {
            Draw.text(ctx, textRenderer, "No media", x + 10, y + 12, Modules.theme().textDim(), false);
            Draw.text(ctx, textRenderer, "play something", x + 10, y + 26, Modules.theme().textDim(), false);
            return;
        }
        var art = Modules.media().artTexture();
        if (art != null) {
            Draw.texture(ctx, art, x + 6, y + 6, 50, 50, 1f);
        } else {
            Draw.artworkPlaceholder(ctx, x + 6, y + 6, 50, Modules.theme(), ui.frameMs * 0.001f);
        }
        Draw.text(ctx, textRenderer, Draw.trim(textRenderer, track.title(), 116), x + 62, y + 10, Modules.theme().text(), false);
        Draw.text(ctx, textRenderer, Draw.trim(textRenderer, track.artist(), 116), x + 62, y + 21, Modules.theme().textDim(), false);
        // progress hairline
        float p = track.progress(System.currentTimeMillis());
        ctx.fill((int) (x + 62), (int) (y + 36), (int) (x + w - 8), (int) (y + 38), Modules.theme().border());
        ctx.fill((int) (x + 62), (int) (y + 36), (int) (x + 62 + (w - 70) * p), (int) (y + 38), Modules.theme().accent());
        Draw.text(ctx, textRenderer, track.playing() ? "NOW PLAYING" : "PAUSED", x + 62, y + 44,
                Modules.theme().accent(), false);
    }

    private void drawModuleList(DrawContext ctx, float x, float y, float w, float ph) {
        Draw.text(ctx, textRenderer, category.label, x + 18, y + 22, Modules.theme().text(), false);
        Draw.text(ctx, textRenderer, Modules.byCategory(category).size() + " modules", x + 18, y + 34, Modules.theme().textDim(), false);
        ctx.fill((int) (x + 18), (int) y + 48, (int) (x + w - 18), (int) y + 49, Modules.theme().border());

        ctx.enableScissor((int) x + 10, (int) y + 54, (int) (x + w), (int) (y + ph - 14));
        float rowY = y + 58 - scroll;
        // rows fade in as the category highlight settles, so tab switches read as one motion
        float rowAlpha = Ease.clamp01(1f - Math.abs(railProgress - category.ordinal()) * 2.2f);
        for (Module module : Modules.byCategory(category)) {
            float rowH = 44;
            boolean hover = ui.hovered(x + 12, rowY, w - 24, rowH) && ui.mouseY > y + 54 && ui.mouseY < y + ph - 14;
            if (hover) {
                ui.hotId = "mod." + module.id;
                if (ui.leftDown && !("mod." + module.id).equals(ui.dragId)) {
                    ui.dragId = "mod." + module.id;
                    if (selected != module) inspectorEase = 0f;
                    selected = module;
                }
            }
            boolean isSelected = module == selected;
            int bg = isSelected ? Modules.theme().surfaceAlt()
                    : hover ? dev.vitrax.core.ColorUtil.withAlpha(Modules.theme().surfaceAlt(), 200) : 0;
            if (bg != 0) {
                Draw.roundedRect(ctx, x + 12, rowY, w - 24, rowH - 4, 8f, bg);
                if (isSelected) ctx.fill((int) (x + 12), (int) rowY + 8, (int) (x + 14), (int) (rowY + rowH - 12), Modules.theme().accent());
            }

            int nameColor = module.enabled() ? Modules.theme().text() : Modules.theme().textDim();
            int descColor = Modules.theme().textDim();
            if (rowAlpha < 0.999f) {
                int a = Math.round(255 * rowAlpha);
                nameColor = dev.vitrax.core.ColorUtil.withAlpha(nameColor, a);
                descColor = dev.vitrax.core.ColorUtil.withAlpha(descColor, a);
            }
            Draw.text(ctx, textRenderer, module.name, x + 24, rowY + 8, nameColor, false);
            Draw.text(ctx, textRenderer, Draw.trim(textRenderer, module.description, (int) w - 90), x + 24, rowY + 21,
                    descColor, false);

            // switch on the right
            float sw = 26, sh = 13;
            float swx = x + w - 22 - sw;
            float swy = rowY + 13;
            boolean swHover = ui.hovered(swx, swy, sw, sh);
            if (swHover) {
                ui.hotId = "sw." + module.id;
                if (ui.leftDown && !("sw." + module.id).equals(ui.dragId)) {
                    ui.dragId = "sw." + module.id;
                    module.setEnabled(!module.enabled());
                }
            }
            Draw.roundedRect(ctx, swx, swy, sw, sh, sh / 2f,
                    module.enabled() ? Modules.theme().accent() : Modules.theme().border());
            if (module.enabled()) Draw.glow(ctx, swx + sw - sh / 2f, swy + sh / 2f, 14f, Modules.theme().accent(90), 0.8f);
            float knobX = module.enabled() ? swx + sw - sh + 2 : swx + 2;
            Draw.circle(ctx, knobX + (sh - 4) / 2f, swy + sh / 2f, (sh - 4) / 2f,
                    module.enabled() ? 0xFFFFFFFF : Modules.theme().textDim());

            rowY += rowH;
        }
        ctx.disableScissor();

        // scrollbar
        var mods = Modules.byCategory(category);
        float contentH = mods.size() * 44f;
        float viewH = ph - 68;
        if (contentH > viewH) {
            float barH = Math.max(24f, viewH * (viewH / contentH));
            float maxScroll = contentH - viewH;
            float t = maxScroll <= 0 ? 0 : (-targetScroll / maxScroll);
            float barY = y + 56 + (viewH - barH) * Math.max(0f, Math.min(1f, t));
            Draw.roundedRect(ctx, x + w - 6, barY, 3, barH, 1.5f, Modules.theme().border());
        }
    }

    private void drawInspector(DrawContext ctx, float x, float y, float w, float ph) {
        if (selected == null) {
            Draw.textCentered(ctx, textRenderer, "select a module", x + w / 2f, y + ph / 2f, Modules.theme().textDim(), false);
            return;
        }

        // content slides a few pixels as you switch modules, so the inspector
        // feels attached to the list rather than teleporting
        float slide = (1f - inspectorEase) * 8f;
        Draw.text(ctx, textRenderer, selected.name, x + 22, y + 22 + slide, Modules.theme().text(), false);
        // trim like the module list does: several descriptions are longer than
        // the inspector is wide and would otherwise run past the panel edge
        Draw.text(ctx, textRenderer,
                Draw.trim(textRenderer, selected.description, (int) w - 44),
                x + 22, y + 34 + slide, Modules.theme().textDim(), false);
        ctx.fill((int) (x + 22), (int) y + 48, (int) (x + w - 14), (int) y + 49, Modules.theme().border());

        ctx.enableScissor((int) x + 14, (int) y + 54, (int) (x + w - 8), (int) (y + ph - 12));
        float cursorY = y + 60 + slide;
        cursorY = drawModuleControls(ctx, selected, x + 22, cursorY, w - 44);
        ctx.disableScissor();
    }

    /** Per-module settings. Kept explicit so each module's options read well. */
    private float drawModuleControls(DrawContext ctx, Module module, float x, float y, float w) {
        switch (module.id) {
            case "killaura" -> {
                widgets.slider(ctx, ui, "ka.range", x, y, w, module.num("range", 4.2f), 1.5f, 8f, "Range", " blocks", v -> module.opt("range", v));
                y += 34;
                widgets.slider(ctx, ui, "ka.aim", x, y, w, module.num("aimspeed", 0.55f), 0.05f, 1f, "Aim speed", "", v -> module.opt("aimspeed", v));
                y += 34;
                widgets.slider(ctx, ui, "ka.rot", x, y, w, module.num("rotation", 1f), 0.1f, 2f, "Rotation", "x", v -> module.opt("rotation", v));
                y += 34;
                widgets.slider(ctx, ui, "ka.delay", x, y, w, module.intOpt("delay", 0), 0f, 10f, "Extra wait after charge", " ticks", v -> module.opt("delay", Math.round(v)));
                y += 22;
                Draw.text(ctx, textRenderer, "Hits when the weapon finishes recharging.", x, y, Modules.theme().textDim(), false);
                y += 16;
                y = boolRow(ctx, x, y, w, "Target players", module.bool("players", true), v -> module.flag("players", v));
                y = boolRow(ctx, x, y, w, "Target mobs", module.bool("mobs", true), v -> module.flag("mobs", v));
                y = boolRow(ctx, x, y, w, "Only visible", module.bool("visible", true), v -> module.flag("visible", v));
                y = boolRow(ctx, x, y, w, "Through walls", module.bool("throughwalls", false), v -> module.flag("throughwalls", v));
            }
            case "aimassist" -> {
                widgets.slider(ctx, ui, "aa.range", x, y, w, module.num("range", 4.5f), 1f, 8f, "Range", " blocks", v -> module.opt("range", v));
                y += 34;
                widgets.slider(ctx, ui, "aa.speed", x, y, w, module.num("speed", 0.14f), 0.02f, 0.6f, "Speed", "", v -> module.opt("speed", v));
                y += 34;
                widgets.slider(ctx, ui, "aa.fov", x, y, w, module.num("fov", 55f), 5f, 180f, "Field of view", "\u00b0", v -> module.opt("fov", v));
                y += 38;
                y = boolRow(ctx, x, y, w, "Vertical aim", module.bool("vertical", true), v -> module.flag("vertical", v));
            }
            case "triggerbot" -> {
                widgets.slider(ctx, ui, "tb.delay", x, y, w, module.intOpt("delay", 0), 0f, 10f, "Extra wait after charge", " ticks", v -> module.opt("delay", Math.round(v)));
                y += 22;
                Draw.text(ctx, textRenderer, "Hits when the weapon finishes recharging.", x, y, Modules.theme().textDim(), false);
                y += 16;
                widgets.slider(ctx, ui, "tb.range", x, y, w, module.num("range", 3.6f), 1f, 6f, "Range", " blocks", v -> module.opt("range", v));
                y += 38;
                y = boolRow(ctx, x, y, w, "Players only", module.bool("playersonly", false), v -> module.flag("playersonly", v));
            }
            case "autoclicker" -> {
                widgets.slider(ctx, ui, "ac.cps", x, y, w, module.intOpt("cps", 12), 2f, 24f, "Max clicks per second", "", v -> module.opt("cps", Math.round(v)));
                y += 22;
                Draw.text(ctx, textRenderer, "Capped by your weapon's recharge speed.", x, y, Modules.theme().textDim(), false);
                y += 16;
                y = boolRow(ctx, x, y, w, "Weapons only", module.bool("onlyweapon", false), v -> module.flag("onlyweapon", v));
            }
            case "fly" -> {
                boolean creative = module.str("mode", "Glide").equals("Creative");
                widgets.segmented(ctx, ui, "fly.mode", x, y, w, new String[]{"Glide", "Creative"},
                        creative ? 1 : 0, i -> module.text("mode", i == 1 ? "Creative" : "Glide"));
                y += 30;
                widgets.slider(ctx, ui, "fly.speed", x, y, w, module.num("speed", 0.28f), 0.05f, 1.2f, "Speed", "", v -> module.opt("speed", v));
                y += 34;
                widgets.slider(ctx, ui, "fly.vert", x, y, w, module.num("vertical", 0.24f), 0.05f, 1f, "Vertical speed", "", v -> module.opt("vertical", v));
            }
            case "sprint" -> {
                y = boolRow(ctx, x, y, w, "Omni-directional", module.bool("omni", false), v -> module.flag("omni", v));
            }
            case "esp" -> {
                widgets.segmented(ctx, ui, "esp.color", x, y, w,
                        new String[]{"Accent", "White", "Rainbow", "Health"},
                        module.intOpt("color", 0), i -> module.opt("color", i));
                y += 30;
                widgets.slider(ctx, ui, "esp.density", x, y, w, module.num("density", 1f), 0.5f, 2.5f, "Density", "x", v -> module.opt("density", v));
                y += 34;
                widgets.slider(ctx, ui, "esp.speed", x, y, w, module.num("speed", 1f), 0.2f, 3f, "Flow speed", "x", v -> module.opt("speed", v));
                y += 34;
                widgets.slider(ctx, ui, "esp.thick", x, y, w, module.num("thickness", 2.4f), 1f, 5f, "Strand width", "", v -> module.opt("thickness", v));
                y += 34;
                widgets.slider(ctx, ui, "esp.strands", x, y, w, module.intOpt("strands", 2), 1f, 4f, "Strands", "", v -> module.opt("strands", Math.round(v)));
                y += 38;
                y = boolRow(ctx, x, y, w, "Players", module.bool("players", true), v -> module.flag("players", v));
                y = boolRow(ctx, x, y, w, "Mobs", module.bool("mobs", false), v -> module.flag("mobs", v));
                y = boolRow(ctx, x, y, w, "Box", module.bool("box", false), v -> module.flag("box", v));
                y = boolRow(ctx, x, y, w, "Health bar", module.bool("health", true), v -> module.flag("health", v));
                y = boolRow(ctx, x, y, w, "Tracer", module.bool("tracer", false), v -> module.flag("tracer", v));
                y = boolRow(ctx, x, y, w, "Through walls", module.bool("throughwalls", false), v -> module.flag("throughwalls", v));
            }
            case "crosshairplasma" -> {
                widgets.slider(ctx, ui, "cp.orbit", x, y, w, module.num("orbit", 1f), 0.4f, 2.5f, "Orbit radius", "x", v -> module.opt("orbit", v));
                y += 34;
                widgets.slider(ctx, ui, "cp.size", x, y, w, module.num("size", 1f), 0.4f, 2.5f, "Blob size", "x", v -> module.opt("size", v));
                y += 34;
                widgets.slider(ctx, ui, "cp.speed", x, y, w, module.num("speed", 1f), 0.2f, 3f, "Spin speed", "x", v -> module.opt("speed", v));
                y += 34;
                widgets.slider(ctx, ui, "cp.boost", x, y, w, module.num("boost", 1f), 0.2f, 2f, "Aura boost", "x", v -> module.opt("boost", v));
                y += 38;
                y = boolRow(ctx, x, y, w, "Hide vanilla crosshair", module.bool("hidevanilla", true), v -> module.flag("hidevanilla", v));
                y = boolRow(ctx, x, y, w, "Aura wake", module.bool("trail", true), v -> module.flag("trail", v));
            }
            case "customsky" -> {
                widgets.segmented(ctx, ui, "sky.preset", x, y, w,
                        new String[]{"Mid", "Violet", "Teal", "Ember", "Void"},
                        module.intOpt("preset", 0), i -> module.opt("preset", i));
                y += 30;
                var sky = (dev.vitrax.modules.visuals.CustomSky) module;
                widgets.colorSwatch(ctx, ui, "sky.top", x, y, sky.topColor(), sky::setTop);
                Draw.text(ctx, textRenderer, "Dome colour", x + 22, y + 3, Modules.theme().text(), false);
                Draw.textRight(ctx, textRenderer, "Horizon", x + w - 24, y + 3, Modules.theme().textDim(), false);
                widgets.colorSwatch(ctx, ui, "sky.horizon", x + w - 18, y, sky.horizonColor(), sky::setHorizon);
                y += 26;
                widgets.slider(ctx, ui, "sky.intensity", x, y, w, module.num("intensity", 1f), 0f, 1f, "Intensity", "", v -> module.opt("intensity", v));
                y += 38;
                y = boolRow(ctx, x, y, w, "Tint fog", module.bool("fog", true), v -> module.flag("fog", v));
                y = boolRow(ctx, x, y, w, "Accent sunset", module.bool("sunset", true), v -> module.flag("sunset", v));
            }
            case "nametags" -> {
                widgets.slider(ctx, ui, "nt.scale", x, y, w, module.num("scale", 1f), 0.5f, 2f, "Scale", "x", v -> module.opt("scale", v));
                y += 38;
                y = boolRow(ctx, x, y, w, "Show health", module.bool("health", true), v -> module.flag("health", v));
                y = boolRow(ctx, x, y, w, "Show distance", module.bool("distance", true), v -> module.flag("distance", v));
                y = boolRow(ctx, x, y, w, "Include mobs", module.bool("mobs", false), v -> module.flag("mobs", v));
            }
            case "trajectories" -> {
                widgets.slider(ctx, ui, "tr.thick", x, y, w, module.num("thickness", 1.6f), 1f, 4f, "Line width", "", v -> module.opt("thickness", v));
                y += 38;
                y = boolRow(ctx, x, y, w, "Impact marker", module.bool("impact", true), v -> module.flag("impact", v));
            }
            case "hitmarker" -> {
                widgets.slider(ctx, ui, "hm.dur", x, y, w, module.num("duration", 260f), 100f, 800f, "Duration", " ms", v -> module.opt("duration", v));
                y += 34;
                widgets.slider(ctx, ui, "hm.size", x, y, w, module.num("size", 1f), 0.5f, 2f, "Size", "x", v -> module.opt("size", v));
                y += 38;
                y = boolRow(ctx, x, y, w, "Sparks", module.bool("sparks", true), v -> module.flag("sparks", v));
            }
            case "mediahud" -> {
                widgets.slider(ctx, ui, "mh.width", x, y, w, module.num("width", 208f), 150f, 320f, "Card width", " px", v -> module.opt("width", v));
                y += 38;
                y = boolRow(ctx, x, y, w, "Show artwork", module.bool("artwork", true), v -> module.flag("artwork", v));
                y = boolRow(ctx, x, y, w, "Show progress", module.bool("progress", true), v -> module.flag("progress", v));
                y = boolRow(ctx, x, y, w, "Show album", module.bool("album", false), v -> module.flag("album", v));
                y += 6;
                Draw.text(ctx, textRenderer, "Backend: " + dev.vitrax.media.NativeLoader.backend(), x, y, Modules.theme().textDim(), false);
                y += 12;
                var t = Modules.media() == null ? dev.vitrax.media.MediaService.Track.NONE : Modules.media().current();
                Draw.text(ctx, textRenderer, t.present() ? Draw.trim(textRenderer, t.title(), (int) w) : "Nothing playing",
                        x, y, Modules.theme().text(), false);
            }
            case "hud" -> {
                widgets.slider(ctx, ui, "hud.scale", x, y, w, module.num("scale", 1f), 0.5f, 2f, "Scale", "x", v -> module.opt("scale", v));
                y += 38;
                y = boolRow(ctx, x, y, w, "Module list", module.bool("modulelist", true), v -> module.flag("modulelist", v));
                y = boolRow(ctx, x, y, w, "Watermark", module.bool("watermark", true), v -> module.flag("watermark", v));
                y = boolRow(ctx, x, y, w, "Spotify card", module.bool("media", true), v -> module.flag("media", v));
            }
            case "selfdestruct" -> {
                Draw.text(ctx, textRenderer, "Unload turns Vitrax off and restores vanilla", x, y, Modules.theme().textDim(), false);
                y += 11;
                Draw.text(ctx, textRenderer, "state. Saved files are only removed if you", x, y, Modules.theme().textDim(), false);
                y += 11;
                Draw.text(ctx, textRenderer, "enable the options below.", x, y, Modules.theme().textDim(), false);
                y += 20;
                y = boolRow(ctx, x, y, w, "Also delete saved settings", module.bool("deletesettings", true), v -> module.flag("deletesettings", v));
                y = boolRow(ctx, x, y, w, "Also remove loader files", module.bool("deleteloader", false), v -> module.flag("deleteloader", v));
                y += 8;
                if (confirmButton(ctx, x, y, w, "Unload Vitrax", confirmSelfDestruct ? "Click again to confirm" : null)) {
                    if (confirmSelfDestruct) {
                        applySelfDestruct();
                    } else {
                        confirmSelfDestruct = true;
                    }
                }
            }
            case "noslow", "fullbright" -> {
                Draw.text(ctx, textRenderer, "No options - toggle from the module list.", x, y, Modules.theme().textDim(), false);
            }
            default -> {
                Draw.text(ctx, textRenderer, "No options.", x, y, Modules.theme().textDim(), false);
            }
        }

        // shared keybind editor at the bottom
        y += 22;
        ctx.fill((int) x, (int) y, (int) (x + w), (int) y + 1, Modules.theme().border());
        y += 10;
        Draw.text(ctx, textRenderer, "Keybind", x, y + 4, Modules.theme().textDim(), false);
        boolean listening = listeningKey && listeningModule == module;
        widgets.keybind(ctx, ui, "kb." + module.id, x + w - 92, y, 92, module.key(), listening, code -> {
            if (code == -1) {
                listeningKey = true;
                listeningModule = module;
            } else {
                module.setKey(code);
                listeningKey = false;
            }
        });
        return y + 24;
    }

    private float boolRow(DrawContext ctx, float x, float y, float w, String label, boolean value,
                          java.util.function.Consumer<Boolean> setter) {
        Draw.text(ctx, textRenderer, label, x, y + 3, Modules.theme().text(), false);
        float sw = 26, sh = 13;
        float swx = x + w - sw;
        boolean hover = ui.hovered(swx, y, sw, sh);
        if (hover) {
            ui.hotId = "row." + label;
            if (ui.leftDown && !("row." + label).equals(ui.dragId)) {
                ui.dragId = "row." + label;
                setter.accept(!value);
            }
        }
        Draw.roundedRect(ctx, swx, y, sw, sh, sh / 2f, value ? Modules.theme().accent() : Modules.theme().border());
        if (value) Draw.glow(ctx, swx + sw - sh / 2f, y + sh / 2f, 14f, Modules.theme().accent(90), 0.8f);
        float knobX = value ? swx + sw - sh + 2 : swx + 2;
        Draw.circle(ctx, knobX + (sh - 4) / 2f, y + sh / 2f, (sh - 4) / 2f,
                value ? 0xFFFFFFFF : Modules.theme().textDim());
        return y + 24;
    }

    private boolean confirmButton(DrawContext ctx, float x, float y, float w, String label, String hint) {
        float h = 26;
        boolean hover = ui.hovered(x, y, w, h);
        if (hover) {
            ui.hotId = "btn." + label;
            if (ui.leftDown && !("btn." + label).equals(ui.dragId)) {
                ui.dragId = "btn." + label;
                return true;
            }
        }
        int bg = hover ? dev.vitrax.core.ColorUtil.withAlpha(0xFFE84A5F, 220) : 0x66E84A5F;
        Draw.roundedRect(ctx, x, y, w, h, 7f, bg);
        Draw.textCentered(ctx, textRenderer, hint == null ? label : hint, x + w / 2f, y + 9, 0xFFFFFFFF, false);
        return false;
    }

    private void drawFooter(DrawContext ctx, float px, float py, float pw) {
        String left = "RShift  toggle  //  Esc  close  //  drag sliders live";
        Draw.text(ctx, textRenderer, left, px + 18, py - 16, Modules.theme().textDim(), false);
        String right = "VITRAX " + (Modules.media() == null ? "" : "• " + dev.vitrax.media.NativeLoader.backend());
        Draw.textRight(ctx, textRenderer, right, px + pw - 18, py - 16, Modules.theme().textDim(), false);
    }

    private void drawToast(DrawContext ctx, float cx, float y) {
        int w = textRenderer.getWidth(toast) + 24;
        Draw.roundedRect(ctx, cx - w / 2f, y, w, 20, 8f, Modules.theme().surface());
        Draw.roundedOutline(ctx, cx - w / 2f, y, w, 20, 8f, Modules.theme().accent(), 1f);
        Draw.textCentered(ctx, textRenderer, toast, cx, y + 6, Modules.theme().text(), false);
    }

    private void showToast(String text) {
        toast = text;
        toastAt = System.currentTimeMillis();
    }

    // ---- input -------------------------------------------------------------
    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double horizontal, double vertical) {
        var mods = Modules.byCategory(category);
        float contentH = mods.size() * 44f;
        float viewH = PANEL_H - 68;
        float maxScroll = Math.max(0, contentH - viewH);
        targetScroll = (float) Math.max(-maxScroll, Math.min(0, targetScroll + vertical * 24));
        return true;
    }

    @Override
    public boolean keyPressed(KeyInput input) {
        int key = input.key();
        if (listeningKey && listeningModule != null) {
            if (key == GLFW.GLFW_KEY_ESCAPE) {
                listeningModule.setKey(0);
            } else {
                listeningModule.setKey(key);
            }
            listeningKey = false;
            return true;
        }
        if (key == GLFW.GLFW_KEY_ESCAPE) {
            close();
            return true;
        }
        return super.keyPressed(input);
    }

    @Override
    public boolean charTyped(CharInput input) {
        return super.charTyped(input);
    }

    @Override
    public boolean mouseClicked(Click click, boolean doubled) {
        return super.mouseClicked(click, doubled);
    }

    @Override
    public void close() {
        Modules.saveAll();
        if (client != null) client.setScreen(null);
    }

    public void applySelfDestruct() {
        var sd = Modules.of(SelfDestruct.class);
        sd.setEnabled(true);
        dev.vitrax.SelfDestructRuntime.run(sd);
        showToast("Vitrax unloaded");
    }
}
