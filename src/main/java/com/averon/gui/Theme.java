package com.averon.gui;

/**
 * Все цвета и размеры GUI. Формат цвета: 0xAARRGGBB.
 * Цвета меню — обычные (не final) поля: Theme.apply(mode) переключает тему на лету.
 * Режимы: 0 = чёрная, 1 = серая, 2 = белая.
 */
public final class Theme {
    private Theme() {}

    public static final String CLIENT_NAME = "AVERON";

    public static final int BLACK = 0, GRAY = 1, WHITE = 2;
    public static int mode = BLACK;

    // ---- динамические цвета меню ----
    public static int ACCENT, TEXT, TEXT_DIM, TEXT_ROW;
    public static int DIM_OVERLAY, WIN_BG, SIDEBAR_BG, BORDER, TITLE_BG;
    public static int ROW_OFF, ROW_ON, ROW_HOVER, BLOCK_BG;
    public static int SLIDER_TRACK, SLIDER_FILL, KNOB, SEARCH_BG, TAB_ACTIVE;
    public static int HUD_ACCENT;

    // ---- фиксированные цвета главного экрана (не зависят от темы) ----
    public static final int TITLE_ACCENT = 0xFF8C7CFF;
    public static final int TITLE_BORDER = 0xFF2E2E52;
    public static final int TITLE_TEXT = 0xFFF2F2FA;

    // ---- размеры ----
    public static final int TITLE_H = 28;
    public static final int SIDE_W = 92;
    public static final int ROW_H = 18;
    public static final int ROW_GAP = 3;
    public static final int PAD = 8;
    public static final int RADIUS = 4;

    // ---- ESP ----
    public static final int ESP_PLAYER = 0xFFFF4D6D;
    public static final int ESP_HOSTILE = 0xFFFFB84D;
    public static final int ESP_PASSIVE = 0xFF4DFF88;

    static {
        apply(BLACK);
    }

    public static void apply(int m) {
        mode = Math.max(0, Math.min(2, m));
        switch (mode) {
            case GRAY -> {
                DIM_OVERLAY = 0x55000000;
                WIN_BG = 0xF02C2C31;
                SIDEBAR_BG = 0xF023232A;
                TITLE_BG = 0xF0262629;
                BORDER = 0xFF4C4C55;
                ROW_OFF = 0xFF38383F;
                ROW_ON = 0xFF5A5A64;
                ROW_HOVER = 0xFF45454D;
                BLOCK_BG = 0xFF303036;
                SLIDER_TRACK = 0xFF55555D;
                SLIDER_FILL = 0xFFEDEDF2;
                KNOB = 0xFFFFFFFF;
                SEARCH_BG = 0xF0222227;
                TAB_ACTIVE = 0xFF4A4A53;
                ACCENT = 0xFFD6D6E0;
                TEXT = 0xFFF0F0F4;
                TEXT_ROW = 0xFFD2D2DA;
                TEXT_DIM = 0xFFA2A2AE;
                HUD_ACCENT = 0xFFC8C8D4;
            }
            case WHITE -> {
                DIM_OVERLAY = 0x33000000;
                WIN_BG = 0xF3F4F4F7;
                SIDEBAR_BG = 0xF3E9E9ED;
                TITLE_BG = 0xF3EDEDF1;
                BORDER = 0xFFCDCDD5;
                ROW_OFF = 0xFFE3E3E8;
                ROW_ON = 0xFFC4C4CE;
                ROW_HOVER = 0xFFD8D8DF;
                BLOCK_BG = 0xFFEEEEF2;
                SLIDER_TRACK = 0xFFB3B3BD;
                SLIDER_FILL = 0xFF2A2A31;
                KNOB = 0xFFFFFFFF;
                SEARCH_BG = 0xFFFFFFFF;
                TAB_ACTIVE = 0xFFD2D2DA;
                ACCENT = 0xFF2A2A32;
                TEXT = 0xFF1A1A20;
                TEXT_ROW = 0xFF34343C;
                TEXT_DIM = 0xFF6E6E7A;
                HUD_ACCENT = 0xFFE4E4EC;
            }
            default -> {
                DIM_OVERLAY = 0x66000000;
                WIN_BG = 0xF0101014;
                SIDEBAR_BG = 0xF00A0A0D;
                TITLE_BG = 0xF00C0C10;
                BORDER = 0xFF2A2A31;
                ROW_OFF = 0xFF18181D;
                ROW_ON = 0xFF2E2E37;
                ROW_HOVER = 0xFF212127;
                BLOCK_BG = 0xFF121216;
                SLIDER_TRACK = 0xFF32323A;
                SLIDER_FILL = 0xFFE8E8EE;
                KNOB = 0xFFFFFFFF;
                SEARCH_BG = 0xF00B0B0E;
                TAB_ACTIVE = 0xFF22222A;
                ACCENT = 0xFFE6E6F0;
                TEXT = 0xFFF2F2F6;
                TEXT_ROW = 0xFFC8C8D2;
                TEXT_DIM = 0xFF8A8A96;
                HUD_ACCENT = 0xFFE6E6F0;
            }
        }
    }
}
