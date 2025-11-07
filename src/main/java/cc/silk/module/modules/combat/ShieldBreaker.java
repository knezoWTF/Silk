package cc.silk.module.modules.combat;

import cc.silk.event.impl.player.AttackEvent;
import cc.silk.event.impl.player.DoAttackEvent;
import cc.silk.event.impl.player.TickEvent;
import cc.silk.mixin.MinecraftClientAccessor;
import cc.silk.module.Category;
import cc.silk.module.Module;
import cc.silk.module.setting.BooleanSetting;
import cc.silk.module.setting.ModeSetting;
import cc.silk.module.setting.NumberSetting;
import cc.silk.utils.friend.FriendManager;
import cc.silk.utils.math.TimerUtil;
import cc.silk.utils.mc.CombatUtil;
import cc.silk.utils.mc.InventoryUtil;
import meteordevelopment.orbit.EventHandler;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.AxeItem;
import net.minecraft.item.Items;
import net.minecraft.util.hit.EntityHitResult;
// recoding this either way so

public final class ShieldBreaker extends Module {
    public static boolean breakingShield = false;

    private final NumberSetting reactionDelay = new NumberSetting("Reaction Delay", 0, 250, 0, 5);
    private final NumberSetting swapDelay = new NumberSetting("Swap Delay", 0, 500, 50, 10);
    private final NumberSetting attackDelay = new NumberSetting("Attack Delay", 0, 500, 50, 10);
    private final NumberSetting swapBackDelay = new NumberSetting("Swap Back Delay", 0, 500, 100, 10);

    private final ModeSetting mode = new ModeSetting("Mode", "Auto", "Auto", "OnHit");
    private final BooleanSetting revertSlot = new BooleanSetting("Revert Slot", true);
    private final BooleanSetting rayTraceCheck = new BooleanSetting("Check Facing", true);
    private final BooleanSetting disableIfUsingItem = new BooleanSetting("Disable if using item", true);
    private final BooleanSetting ignoreFriends = new BooleanSetting("Ignore Friends", false);

    private final TimerUtil reactionTimer = new TimerUtil();
    private final TimerUtil swapTimer = new TimerUtil();
    private final TimerUtil attackTimer = new TimerUtil();
    private final TimerUtil swapBackTimer = new TimerUtil();

    private int savedSlot = -1;
    private boolean lastAttackPressed = false;

    public ShieldBreaker() {
        super("Shield Breaker", "Automatically breaks the opponent's shield", -1, Category.COMBAT);
        this.addSettings(mode, reactionDelay, swapDelay, attackDelay, swapBackDelay,
                revertSlot, rayTraceCheck, disableIfUsingItem, ignoreFriends);
    }

    @EventHandler
    private void onAttackEvent(DoAttackEvent event) {
        if (isNull()) return;
        if (mode.getMode().equals("OnHit")) {
            lastAttackPressed = true;
        }
    }

    @EventHandler
    private void onTickEvent(TickEvent event) {
        if (isNull() || mc.currentScreen != null) return;
        if (!InventoryUtil.hasWeapon(AxeItem.class)) return;
        if (mc.player.isUsingItem() && disableIfUsingItem.getValue()) return;
        if (!(mc.crosshairTarget instanceof EntityHitResult entityHit)) return;
        if (!(entityHit.getEntity() instanceof PlayerEntity target)) return;
        if (FriendManager.isFriend(target.getUuid()) && ignoreFriends.getValue()) return;

        boolean isBlocking = target.isBlocking() && target.isHolding(Items.SHIELD);
        boolean canBreak = !rayTraceCheck.getValue() || !CombatUtil.isShieldFacingAway(target);
        boolean shouldActivate = mode.getMode().equals("Auto") || (mode.getMode().equals("OnHit") && lastAttackPressed);

        if (isBlocking && canBreak && shouldActivate) {

            if (!(mc.player.getMainHandStack().getItem() instanceof AxeItem)) {
                if (reactionTimer.hasElapsedTime(reactionDelay.getValueInt()) && swapTimer.hasElapsedTime(swapDelay.getValueInt())) {
                    breakingShield = true;
                    if (savedSlot == -1) savedSlot = mc.player.getInventory().getSelectedSlot();
                    InventoryUtil.swapToWeapon(AxeItem.class);
                    attackTimer.reset();
                }
            }

            if (mc.player.getMainHandStack().getItem() instanceof AxeItem) {
                if (attackTimer.hasElapsedTime(attackDelay.getValueInt()) || savedSlot == -1) {
                    ((MinecraftClientAccessor) mc).invokeDoAttack();
                    attackTimer.reset();
                    swapBackTimer.reset();
                    breakingShield = false;
                }
            }

            if (mode.getMode().equals("OnHit")) lastAttackPressed = false;

        } else {
            if (!reactionTimer.hasElapsedTime(reactionDelay.getValueInt() / 2)) reactionTimer.reset();

            if (savedSlot != -1 && swapBackTimer.hasElapsedTime(swapBackDelay.getValueInt())) {
                if (revertSlot.getValue()) mc.player.getInventory().setSelectedSlot(savedSlot);
                savedSlot = -1;
            }
        }
    }



    @Override
    public void onDisable() {
        if (savedSlot != -1 && revertSlot.getValue()) {
            mc.player.getInventory().setSelectedSlot(savedSlot);
        }
        savedSlot = -1;
        breakingShield = false;
        lastAttackPressed = false;
        super.onDisable();
    }

}
