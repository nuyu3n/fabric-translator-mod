package com.nuyuchi.translator;

import java.nio.file.Path;

import net.minecraft.client.KeyMapping;
import net.minecraft.client.input.KeyEvent;

/** ローダーごとに実装が違う処理。 */
public interface Platform {
    Path configDir();

    /** 画面を開いている時に押されたキーが、割り当てと一致するか。 */
    boolean keyMatches(KeyMapping key, KeyEvent event);
}
