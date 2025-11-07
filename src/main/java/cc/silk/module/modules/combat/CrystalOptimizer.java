package cc.silk.module.modules.combat;

import cc.silk.event.impl.player.DoAttackEvent;
import cc.silk.module.Category;
import cc.silk.module.Module;
import meteordevelopment.orbit.EventHandler;
import net.minecraft.entity.Entity;
import net.minecraft.entity.decoration.EndCrystalEntity;
import net.minecraft.entity.effect.StatusEffectInstance;
import net.minecraft.entity.effect.StatusEffects;
import net.minecraft.registry.tag.ItemTags;
import net.minecraft.util.hit.EntityHitResult;
import net.minecraft.util.hit.HitResult;

public final class CrystalOptimizer extends Module {

    public CrystalOptimizer() {
        super("Crystal Optimizer", "Makes crystals disappear faster client-side for quicker placement.", -1, Category.COMBAT);
    }

    @EventHandler
    private void onAttackEvent(DoAttackEvent event) {
        if (isNull() || mc.crosshairTarget == null) return;
        if (mc.crosshairTarget.getType() != HitResult.Type.ENTITY) return;
        if (!(mc.crosshairTarget instanceof EntityHitResult hit)) return;

        Entity target = hit.getEntity();
        if (!(target instanceof EndCrystalEntity crystal)) return;

        StatusEffectInstance weakness = mc.player.getStatusEffect(StatusEffects.WEAKNESS);
        StatusEffectInstance strength = mc.player.getStatusEffect(StatusEffects.STRENGTH);

        boolean canAttack =
                (weakness == null)
                        || (strength != null && strength.getAmplifier() > weakness.getAmplifier())
                        || mc.player.getMainHandStack().isIn(ItemTags.SWORDS)
                        || mc.player.getMainHandStack().isIn(ItemTags.PICKAXES)
                        || mc.player.getMainHandStack().isIn(ItemTags.AXES)
                        || mc.player.getMainHandStack().isIn(ItemTags.SHOVELS);

        if (!canAttack) return;

        // Fast client-side removal
        crystal.setRemoved(Entity.RemovalReason.KILLED); // marks the entity as removed
        crystal.onRemoved(); // triggers removal logic (particles, sounds)
        mc.world.removeEntity(crystal.getId(), Entity.RemovalReason.KILLED); // forcibly remove from world
    }
}
