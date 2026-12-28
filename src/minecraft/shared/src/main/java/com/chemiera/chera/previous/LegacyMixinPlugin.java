package com.chemiera.chera.previous;

import java.io.IOException;
import java.util.List;
import java.util.Set;
import org.objectweb.asm.ClassReader;
import org.objectweb.asm.Opcodes;
import org.objectweb.asm.tree.ClassNode;
import org.objectweb.asm.tree.MethodInsnNode;
import org.spongepowered.asm.mixin.extensibility.IMixinConfigPlugin;
import org.spongepowered.asm.mixin.extensibility.IMixinInfo;
import org.spongepowered.asm.service.MixinService;

/**
 * Selects the two backports independently, before target transformation. Read Machinera's class
 * resources only. Loading a game class at this point would preempt this or another addon's mixins.
 */
public final class LegacyMixinPlugin implements IMixinConfigPlugin {
    private static final String HOST = "com/machinera/mhera/";
    private boolean apply;

    @Override
    public void onLoad(String mixinPackage) {
        apply =
                switch (mixinPackage) {
                    case "com.chemiera.chera.batchmixin" -> !hasNativeMigration();
                    case "com.chemiera.chera.legacy" -> needsDeferredTags();
                    default ->
                            throw new IllegalArgumentException(
                                    "Unexpected mixin package " + mixinPackage);
                };
    }

    @Override
    public boolean shouldApplyMixin(String targetClassName, String mixinClassName) {
        return apply;
    }

    private static boolean hasNativeMigration() {
        // A backport can provide batch reconciliation independently of recipe catalog sync.
        var migration = read("content/BatchMigration", ClassReader.SKIP_CODE);
        int api = Opcodes.ACC_PUBLIC | Opcodes.ACC_STATIC;
        return migration != null
                && migration.methods.stream()
                        .anyMatch(
                                m ->
                                        (m.access & api) == api
                                                && m.name.equals("review")
                                                && m.desc.equals(
                                                        "(IJJZZZ)Lcom/machinera/mhera/content/BatchMigration$Review;"));
    }

    private static boolean needsDeferredTags() {
        var owner = read("industrial/ChemicalPoolNative", 0);
        if (owner == null) return false;
        boolean traverses = false;
        for (var method : owner.methods) {
            for (var instruction : method.instructions) {
                if (!(instruction instanceof MethodInsnNode call)) continue;
                if (call.owner.equals("net/minecraft/core/HolderSet$Named")
                        && call.name.equals("isBound")
                        && call.desc.equals("()Z")) return false;
                if (method.name.equals("bindOreCooking")
                        && method.desc.equals(
                                "(Lnet/neoforged/neoforge/event/ModifyRecipeJsonsEvent;)V")
                        && call.owner.equals("java/util/stream/Stream")
                        && call.name.equals("flatMap")) traverses = true;
            }
        }
        return traverses;
    }

    private static ClassNode read(String name, int flags) {
        String path = HOST + name + ".class";
        try (var source = MixinService.getService().getResourceAsStream(path)) {
            if (source == null) return null;
            var node = new ClassNode();
            new ClassReader(source)
                    .accept(node, flags | ClassReader.SKIP_DEBUG | ClassReader.SKIP_FRAMES);
            return node;
        } catch (IOException cause) {
            throw new IllegalStateException("Cannot inspect Machinera resource " + path, cause);
        }
    }

    @Override
    public String getRefMapperConfig() {
        return null;
    }

    @Override
    public void acceptTargets(Set<String> own, Set<String> others) {}

    @Override
    public List<String> getMixins() {
        return null;
    }

    @Override
    public void preApply(String target, ClassNode node, String mixin, IMixinInfo info) {}

    @Override
    public void postApply(String target, ClassNode node, String mixin, IMixinInfo info) {}
}
