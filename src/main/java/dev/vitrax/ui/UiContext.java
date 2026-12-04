package dev.vitrax.ui;

/**
 * Immediate-mode UI context: the single source of truth for hover, click and
 * drag state inside one frame. Reset every frame, so widgets never hold stale
 * references.
 */
public final class UiContext {
    public float mouseX;
    public float mouseY;
    public boolean leftDown;
    public boolean rightDown;
    public int scroll;

    /** Widget that currently owns a drag (slider, colour picker, window). */
    public String dragId;
    public float dragStartX;
    public float dragStartY;
    public float dragAnchor;

    /** Set by the widget under the cursor so the panel can consume clicks. */
    public String hotId;
    /** Widget that should receive keyboard input this frame. */
    public String focusId;
    public StringBuilder textBuffer;
    public int caret;

    public long frameMs;
    public float deltaMs;

    public void beginFrame(float mouseX, float mouseY, boolean leftDown, boolean rightDown,
                           int scroll, long frameMs, float deltaMs) {
        this.mouseX = mouseX;
        this.mouseY = mouseY;
        this.leftDown = leftDown;
        this.rightDown = rightDown;
        this.scroll = scroll;
        this.frameMs = frameMs;
        this.deltaMs = deltaMs;
        this.hotId = null;
    }

    public void endFrame() {
        if (!leftDown && dragId != null && !"window".equals(dragId) && !"scroll".equals(dragId)) {
            dragId = null;
        }
    }

    public boolean hovered(float x, float y, float w, float h) {
        return mouseX >= x && mouseX < x + w && mouseY >= y && mouseY < y + h;
    }

    public boolean beginDrag(String id, float anchor) {
        if (dragId == null) {
            dragId = id;
            dragStartX = mouseX;
            dragStartY = mouseY;
            dragAnchor = anchor;
            return true;
        }
        return false;
    }

    public boolean dragging(String id) {
        return id.equals(dragId) && leftDown;
    }
}
