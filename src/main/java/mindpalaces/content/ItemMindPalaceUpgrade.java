package mindpalaces.content;

import mindpalaces.MindPalaces;
import mindpalaces.Tags;
import mindpalaces.mindpalace.MindPalaceData;
import mindpalaces.mindpalace.MindPalaceLayout;
import net.minecraft.client.resources.I18n;
import net.minecraft.client.renderer.block.model.ModelResourceLocation;
import net.minecraft.client.util.ITooltipFlag;
import net.minecraft.creativetab.CreativeTabs;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.util.EnumActionResult;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.EnumHand;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.text.TextComponentTranslation;
import net.minecraft.world.World;
import net.minecraftforge.client.event.ModelRegistryEvent;
import net.minecraftforge.client.model.ModelLoader;
import net.minecraftforge.event.RegistryEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.relauncher.Side;
import net.minecraftforge.fml.relauncher.SideOnly;

import javax.annotation.Nonnull;
import javax.annotation.Nullable;
import java.util.List;

/** Expands the mind palace when used on one of its walls */
public class ItemMindPalaceUpgrade extends Item {
    public static final ItemMindPalaceUpgrade WALL = new ItemMindPalaceUpgrade(MindPalaceLayout.Expansion.WALL, "wall_upgrade");
    public static final ItemMindPalaceUpgrade ROOM = new ItemMindPalaceUpgrade(MindPalaceLayout.Expansion.ROOM, "room_upgrade");

    private final MindPalaceLayout.Expansion expansion;

    private ItemMindPalaceUpgrade(MindPalaceLayout.Expansion expansion, String name) {
        this.expansion = expansion;
        this.setRegistryName(Tags.MODID, name);
        this.setTranslationKey(Tags.MODID + "." + name);
        this.setCreativeTab(CreativeTabs.MISC);
    }

    @Override
    @Nonnull
    public EnumActionResult onItemUse(EntityPlayer player, World world, BlockPos pos, EnumHand hand, EnumFacing facing, float hitX, float hitY, float hitZ) {
        if (world.provider.getDimension() != MindPalaces.DIMENSION_ID) return EnumActionResult.PASS;
        if (world.isRemote) return EnumActionResult.SUCCESS;

        MindPalaceLayout.ExpandResult result = MindPalaceData.get().expand(player, expansion, pos, facing);
        player.sendStatusMessage(new TextComponentTranslation(result.getTranslationKey()), true);
        if (result != MindPalaceLayout.ExpandResult.SUCCESS) return EnumActionResult.FAIL;

        if (!player.capabilities.isCreativeMode) player.getHeldItem(hand).shrink(1);
        return EnumActionResult.SUCCESS;
    }

    @Override
    @SideOnly(Side.CLIENT)
    public void addInformation(@Nonnull ItemStack stack, @Nullable World world, @Nonnull List<String> tooltip, @Nonnull ITooltipFlag flag) {
        tooltip.add(I18n.format(this.getTranslationKey() + ".desc"));
    }

    @Mod.EventBusSubscriber(modid = Tags.MODID)
    public static class EventHandler {
        @SubscribeEvent
        public static void registerItems(RegistryEvent.Register<Item> event) {
            event.getRegistry().registerAll(WALL, ROOM);
        }

        @SubscribeEvent
        @SideOnly(Side.CLIENT)
        public static void registerModels(ModelRegistryEvent event) {
            for (Item item : new Item[]{WALL, ROOM})
                ModelLoader.setCustomModelResourceLocation(item, 0, new ModelResourceLocation(item.getRegistryName(), "inventory"));
        }
    }
}
