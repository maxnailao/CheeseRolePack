package com.cheese.rolepack.compat;

import com.cheese.rolepack.CheeseRolePack;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.server.level.ServerPlayer;

/**
 * 可选桥接 {@code western_cowboy}（Train double-kghua 3.5.0）的「巨化」修饰符。
 * 未安装 {@code western_cowboy} 时绝不加载其类，避免 {@code NoClassDefFoundError}。
 */
public final class CowboyGigantismCompat {

    private static final boolean COWBOY_LOADED = FabricLoader.getInstance().isModLoaded("western_cowboy");

    private CowboyGigantismCompat() {
    }

    public static boolean tryBind(ServerPlayer player) {
        if (!COWBOY_LOADED || player == null) {
            return false;
        }
        return Impl.tryBind(player);
    }

    public static void remove(ServerPlayer player) {
        if (!COWBOY_LOADED || player == null) {
            return;
        }
        Impl.remove(player);
    }

    private static final class Impl {

        private static boolean apiReady;

        private static boolean tryBind(ServerPlayer player) {
            try {
                if (!apiReady) {
                    com.cowboymod.modifier.CowboyModifiers.register();
                    apiReady = true;
                }
                var modifier = com.cowboymod.modifier.CowboyModifiers.GIGANTISM;
                if (modifier == null) {
                    return false;
                }
                var component = org.agmas.harpymodloader.component.WorldModifierComponent
                        .getInstance(player.level());
                if (component == null) {
                    return false;
                }
                if (!component.isModifier(player, modifier)) {
                    component.addModifier(player.getUUID(), modifier);
                    CheeseRolePack.LOGGER.info("[肥宅] 已绑定巨化修饰符 {}", modifier.identifier());
                } else {
                    CheeseRolePack.LOGGER.debug("[肥宅] 巨化修饰符已存在，跳过");
                }
                return true;
            } catch (Throwable t) {
                CheeseRolePack.LOGGER.debug("[肥宅] 巨化修饰符绑定失败", t);
                return false;
            }
        }

        private static void remove(ServerPlayer player) {
            try {
                var modifier = com.cowboymod.modifier.CowboyModifiers.GIGANTISM;
                if (modifier == null) {
                    return;
                }
                var component = org.agmas.harpymodloader.component.WorldModifierComponent
                        .getInstance(player.level());
                if (component != null) {
                    component.removeModifier(player.getUUID(), modifier);
                    CheeseRolePack.LOGGER.info("[肥宅] 已移除巨化修饰符 {}", modifier.identifier());
                }
            } catch (Throwable t) {
                CheeseRolePack.LOGGER.debug("[肥宅] 移除巨化修饰符失败", t);
            }
        }
    }
}
