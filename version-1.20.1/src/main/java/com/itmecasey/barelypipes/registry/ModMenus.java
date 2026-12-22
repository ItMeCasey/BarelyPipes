package com.itmecasey.barelypipes.registry;

import com.itmecasey.barelycore.api.menu.BarelyCoreMenu;
import com.itmecasey.barelycore.api.network.PayloadCodec;
import com.itmecasey.barelypipes.BarelyPipes;
import com.itmecasey.barelypipes.conduit.config.PipeConfigMenu;

/** The menu types Barely Pipes adds. */
public final class ModMenus {
    /** The pipe screen. Its client copy is built from the data {@link PipeConfigMenu#open} sends. */
    public static final BarelyCoreMenu<PipeConfigMenu, PipeConfigMenu.OpenData> PIPE_CONFIG =
            BarelyCoreMenu.register(BarelyPipes.MODID, "pipe_config",
                    PayloadCodec.of((buf, data) -> data.write(buf), PipeConfigMenu.OpenData::read), PipeConfigMenu::new);

    private ModMenus() {
    }

    /** Registers everything above; call once while the mod is being constructed. */
    public static void init() {
    }
}
