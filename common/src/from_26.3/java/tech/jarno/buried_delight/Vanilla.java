package tech.jarno.buried_delight;

import com.mojang.serialization.Codec;
import net.minecraft.core.HolderSet;
import net.minecraft.core.registries.Registries;
import net.minecraft.core.registries.codec.RegistryCodecs;
import net.minecraft.util.Prediction;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.storage.loot.providers.number.ints.ContextIntProviders;

/** The vanilla calls that differ between the Minecraft versions this branch builds for. */
public final class Vanilla {
    public static final Codec<HolderSet<Block>> BLOCKS_CODEC = RegistryCodecs.holderSet(Registries.BLOCK);

    private Vanilla() {
    }

    /** Charred leftovers are good for something: they burn half as long as coal, and compost like a crop. */
    public static Item.Properties charredLeftovers(Item.Properties properties) {
        return properties.cookingFuel(ContextIntProviders.COOKING_TIME_HANGING_SIGNS).compostable(ContextIntProviders.COMPOSTABLE_MEDIUM);
    }

    public static BlockBehaviour.Properties neverBlocksView(BlockBehaviour.Properties properties) {
        return properties.isViewBlocking((state, level, pos, nearPlane) -> false);
    }

    public static void drop(Player player, ItemStack stack) {
        player.drop(stack, false, Prediction.SERVER_ONLY);
    }
}
