package pl.leki.zapas;

/** Motywy: tło, karta, tekst, przygaszony, akcent, tekst na akcencie, jasne wypełnienie. */
class Palette {
    static final String[] NAMES = {"Lawenda", "Sakura", "Mięta", "Ocean", "Matcha", "Północ"};
    static final int[] MEDS = {0xFF9B72F2, 0xFFEC6A9C, 0xFF2FB8A0, 0xFF4A90E2, 0xFFE8A33D, 0xFF7CB342, 0xFFE57353, 0xFF26A9CE};

    private static final int[][] LIGHT = {
        {0xFFFBF7FC, 0xFFFFFFFF, 0xFF221C2B, 0xFF75697F, 0xFF8B5CF6, 0xFFFFFFFF, 0xFFF0E9FE},
        {0xFFFFF5F7, 0xFFFFFFFF, 0xFF33202A, 0xFF8A6B78, 0xFFD9558A, 0xFFFFFFFF, 0xFFFDE4EE},
        {0xFFF2FBF8, 0xFFFFFFFF, 0xFF16302B, 0xFF5F7D76, 0xFF14927C, 0xFFFFFFFF, 0xFFDBF4EE},
        {0xFFF3F7FD, 0xFFFFFFFF, 0xFF15233A, 0xFF61708A, 0xFF2764C5, 0xFFFFFFFF, 0xFFE0ECFC},
        {0xFFF8F5E9, 0xFFFFFDF6, 0xFF29301C, 0xFF717757, 0xFF66842F, 0xFFFFFFFF, 0xFFE9EFD3},
    };
    private static final int[][] DARK = {
        {0xFF131118, 0xFF1E1B26, 0xFFF1ECF7, 0xFFA79DB5, 0xFFB79CFF, 0xFF1E1238, 0xFF2D2740},
        {0xFF181115, 0xFF261A21, 0xFFF9ECF1, 0xFFBB9DA9, 0xFFFF9DC2, 0xFF3D0F24, 0xFF3D2832},
        {0xFF0E1715, 0xFF172321, 0xFFE8F6F2, 0xFF94B0A9, 0xFF6FDDC4, 0xFF04332B, 0xFF213733},
        {0xFF0D131F, 0xFF161F30, 0xFFE9F0FC, 0xFF96A6C2, 0xFF86B4FF, 0xFF08244D, 0xFF22314C},
        {0xFF14160F, 0xFF1F2318, 0xFFF0F2E4, 0xFFA8AE92, 0xFFB5D27A, 0xFF21300A, 0xFF30371F},
    };
    private static final int[] MIDNIGHT = {0xFF000000, 0xFF101014, 0xFFF2F2F5, 0xFF8F8F9C, 0xFF9D8CFF, 0xFF120A33, 0xFF1D1B2C};

    final int bg, card, text, muted, accent, onAccent, tonal;
    final boolean dark;

    Palette(int theme, boolean dark) {
        this.dark = dark || theme == 5;
        int[] p = theme == 5 ? MIDNIGHT : (this.dark ? DARK : LIGHT)[theme];
        bg = p[0]; card = p[1]; text = p[2]; muted = p[3]; accent = p[4]; onAccent = p[5]; tonal = p[6];
    }

    int good() { return dark ? 0xFF5FD3A8 : 0xFF1FA87A; }
    int bad() { return dark ? 0xFFFF7F98 : 0xFFD63D5E; }
    int auto() { return dark ? 0xFF6E6A7A : 0xFFB9B4C2; }
}
