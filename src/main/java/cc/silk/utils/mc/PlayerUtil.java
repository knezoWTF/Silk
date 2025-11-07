package cc.silk.utils.mc;

import cc.silk.utils.IMinecraft;
import lombok.Getter;
import lombok.experimental.UtilityClass;
import net.minecraft.item.ItemStack;
import net.minecraft.registry.tag.ItemTags;

@UtilityClass
@Getter
public final class PlayerUtil implements IMinecraft {
    public static boolean isHoldingSword() {
        assert mc.player != null;
        ItemStack mainHandStack = mc.player.getMainHandStack();
        return mainHandStack.isIn(ItemTags.SWORDS);
    }
}
