package io.github.iapor.hexmedia.mixin;

import io.github.iapor.hexmedia.Hexmedia;
import org.objectweb.asm.tree.ClassNode;
import org.spongepowered.asm.mixin.extensibility.IMixinConfigPlugin;
import org.spongepowered.asm.mixin.extensibility.IMixinInfo;

import java.util.List;
import java.util.Set;

// disable MixinDatagenMain if we're not running the datagen task, since it's not necessary at any other time
public class HexmediaMixinConfigPlugin implements IMixinConfigPlugin {
    /**
     * 开发环境（Fabric dev / Forge dev）里 mixin 的 refmap 与正式环境不一致，
     * 自定义 mixin 在开发环境应用会失败（例如 Forge 数据生成）。开发环境直接跳过，
     * 正式环境（Fabric/Forge 生产）照常应用。
     */
    private static final boolean DEV = isDevelopmentEnvironment();

    private static boolean isDevelopmentEnvironment() {
        try {
            Class<?> fabricLoader = Class.forName("net.fabricmc.loader.api.FabricLoader");
            Object instance = fabricLoader.getMethod("getInstance").invoke(null);
            if ((Boolean) fabricLoader.getMethod("isDevelopmentEnvironment").invoke(instance)) return true;
        } catch (Throwable ignored) {
            // not Fabric
        }
        try {
            Class<?> fmlLoader = Class.forName("net.minecraftforge.fml.loading.FMLLoader");
            Object production = fmlLoader.getMethod("isProduction").invoke(null);
            return !(Boolean) production;
        } catch (Throwable ignored) {
            // not Forge
        }
        return false;
    }

    @Override
    public boolean shouldApplyMixin(String targetClassName, String mixinClassName) {
        if (mixinClassName.equals("io.github.iapor.hexmedia.mixin.MixinDatagenMain")) {
            var shouldApply = System.getProperty("hexmedia.apply-datagen-mixin", "false").equals("true");
            if (shouldApply) {
                Hexmedia.LOGGER.warn("Applying datagen mixin to {}. This should not happen if not running datagen!", targetClassName);
            }
            return shouldApply;
        }
        if (DEV) return false;
        return true;
    }

    @Override
    public void onLoad(String mixinPackage) {}

    @Override
    public String getRefMapperConfig() { return null; }

    @Override
    public void acceptTargets(Set<String> myTargets, Set<String> otherTargets) {}

    @Override
    public List<String> getMixins() { return null; }

    @Override
    public void preApply(String targetClassName, ClassNode targetClass, String mixinClassName, IMixinInfo mixinInfo) {}

    @Override
    public void postApply(String targetClassName, ClassNode targetClass, String mixinClassName, IMixinInfo mixinInfo) {}
}
