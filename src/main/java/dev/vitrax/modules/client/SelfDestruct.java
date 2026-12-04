package dev.vitrax.modules.client;

import dev.vitrax.modules.Category;
import dev.vitrax.modules.Module;

/**
 * Self Destruct.
 *
 * Two levels, chosen in the menu so a stray click can't wipe anything:
 *   - Unload: disables every module, restores vanilla state and stops the mod
 *     for this session. The jar stays installed.
 *   - Full: as above, then deletes Vitrax's saved settings and its copied
 *     native library, and reports which files a loader removal needs. The jar
 *     itself is intentionally never deleted by the process that is running
 *     from it - that is a guaranteed file lock on Windows.
 */
public class SelfDestruct extends Module {
    public SelfDestruct() {
        super("selfdestruct", "Self Destruct", "Unload Vitrax, or wipe its files too.", Category.CLIENT);
    }

    public boolean deleteLoader() { return bool("deleteloader", false); }
    public boolean deleteSettings() { return bool("deletesettings", true); }
    public boolean confirmed() { return bool("confirmed", false); }
}
