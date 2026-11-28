package com.ayush.blazesmpquests;

import org.bukkit.Material;
import java.util.List;

public record Quest(
        String id,
        String category,
        String difficulty,
        Material icon,
        String name,
        List<String> description,
        String type,
        String target,
        int amount,
        double money,
        int xpPoints,
        int xpLevels,
        List<String> commands,
        boolean oneTimeGlobal
) {}
