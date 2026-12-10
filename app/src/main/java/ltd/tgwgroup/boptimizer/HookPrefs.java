package ltd.tgwgroup.boptimizer;

public final class HookPrefs {
    public static final String MODULE_PACKAGE = "ltd.tgwgroup.boptimizer";
    public static final String PREFS_NAME = "boptimizer_prefs";
    public static final String KEY_BLOCK_MEDIA_SESSION = "block_media_session";
    // Keep the stored key so the existing switch keeps its value after upgrading.
    public static final String KEY_BLOCK_BASIC_STATE = "block_smaps_monitor";

    private HookPrefs() {}
}
