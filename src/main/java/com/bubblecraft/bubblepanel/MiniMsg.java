package com.bubblecraft.bubblepanel;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.TextColor;
import net.kyori.adventure.text.format.TextDecoration;
import net.kyori.adventure.text.minimessage.MiniMessage;

public class MiniMsg {
    private static final MiniMessage MM = MiniMessage.miniMessage();

    public static Component parse(String s) {
        // Support for legacy-style placeholders like <dark_purple>, <red>, hex <#RRGGBB> and <b>
        // We just feed directly to MiniMessage, which already understands these forms.
        return MM.deserialize(s);
    }
}
