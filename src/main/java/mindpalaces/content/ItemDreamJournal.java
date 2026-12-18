package mindpalaces.content;

import mindpalaces.Tags;
import net.minecraft.client.resources.I18n;
import net.minecraft.client.renderer.block.model.ModelResourceLocation;
import net.minecraft.client.util.ITooltipFlag;
import net.minecraft.creativetab.CreativeTabs;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.util.ActionResult;
import net.minecraft.util.EnumActionResult;
import net.minecraft.util.EnumHand;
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
import java.util.UUID;

/** Lets anyone holding it while traveling dream in the mind palace of the player who signed it. Gets signed by crafting it or by using a blank one. */
public class ItemDreamJournal extends Item {
    public static final ItemDreamJournal INSTANCE = new ItemDreamJournal();

    private static final String SIGNER = "signer";
    private static final String SIGNER_NAME = "signerName";

    private ItemDreamJournal() {
        this.setRegistryName(Tags.MODID, "dream_journal");
        this.setTranslationKey(Tags.MODID + ".dream_journal");
        this.setCreativeTab(CreativeTabs.MISC);
    }

    @Nullable
    public static UUID getSigner(ItemStack stack) {
        if (stack.getItem() != INSTANCE || stack.getTagCompound() == null || !stack.getTagCompound().hasKey(SIGNER)) return null;
        try {
            return UUID.fromString(stack.getTagCompound().getString(SIGNER));
        } catch (IllegalArgumentException e) {
            return null;
        }
    }

    public static String getSignerName(ItemStack stack) {
        return stack.getTagCompound() == null ? "" : stack.getTagCompound().getString(SIGNER_NAME);
    }

    private static void sign(ItemStack stack, EntityPlayer player) {
        NBTTagCompound tag = stack.getTagCompound() == null ? new NBTTagCompound() : stack.getTagCompound();
        tag.setString(SIGNER, player.getUniqueID().toString());
        tag.setString(SIGNER_NAME, player.getName());
        stack.setTagCompound(tag);
    }

    @Override
    public void onCreated(@Nonnull ItemStack stack, @Nonnull World world, @Nonnull EntityPlayer player) {
        if (getSigner(stack) == null) sign(stack, player);
    }

    @Override
    @Nonnull
    public ActionResult<ItemStack> onItemRightClick(@Nonnull World world, @Nonnull EntityPlayer player, @Nonnull EnumHand hand) {
        ItemStack stack = player.getHeldItem(hand);
        if (getSigner(stack) != null) return new ActionResult<>(EnumActionResult.PASS, stack);
        if (!world.isRemote) {
            sign(stack, player);
            player.sendStatusMessage(new TextComponentTranslation("item.mindpalaces.dream_journal.signed"), true);
        }
        return new ActionResult<>(EnumActionResult.SUCCESS, stack);
    }

    @Override
    @SideOnly(Side.CLIENT)
    public void addInformation(@Nonnull ItemStack stack, @Nullable World world, @Nonnull List<String> tooltip, @Nonnull ITooltipFlag flag) {
        if (getSigner(stack) == null) {
            tooltip.add(I18n.format(this.getTranslationKey() + ".blank"));
            return;
        }
        tooltip.add(I18n.format(this.getTranslationKey() + ".signer", getSignerName(stack)));
        tooltip.add(I18n.format(this.getTranslationKey() + ".desc"));
    }

    @Mod.EventBusSubscriber(modid = Tags.MODID)
    public static class EventHandler {
        @SubscribeEvent
        public static void registerItems(RegistryEvent.Register<Item> event) {
            event.getRegistry().register(INSTANCE);
        }

        @SubscribeEvent
        @SideOnly(Side.CLIENT)
        public static void registerModels(ModelRegistryEvent event) {
            ModelLoader.setCustomModelResourceLocation(INSTANCE, 0, new ModelResourceLocation(INSTANCE.getRegistryName(), "inventory"));
        }
    }
}
