package dev.lumenmc.cosmetics.pets;

import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Container;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.SimpleMenuProvider;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.ChestMenu;
import net.minecraft.world.inventory.ContainerInput;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.item.component.ItemLore;

import java.util.List;

/**
 * Chooser for the variant of a pet: a vanilla 3-row chest ({@code generic_9x3}) of vanilla items tagged with custom_data, so it
 * works for players without the mod. Every click is cancelled; the clicked entry is applied on the server thread.
 */
public final class PetVariantMenu extends ChestMenu {
    public static final String KEY = "lumencosmetics_pet_variant";
    private final ServerPlayer owner;
    private final PetSkin skin;
    private PetChoice choice;
    private final List<String> ids;

    private PetVariantMenu(int id, Inventory inv, Container container, ServerPlayer owner, PetSkin skin, PetChoice choice) {
        super(MenuType.GENERIC_9x3, id, inv, container, 3);
        this.owner = owner;
        this.skin = skin;
        this.choice = choice;
        List<String> list = new java.util.ArrayList<>();
        list.add("");
        for (PetVariants.Variant v : PetVariants.of(skin.entity())) list.add(v.id());
        this.ids = list;
        fill(container, skin, choice);
    }

    /** The menu itself, without opening it (tests drive clicks on it directly). */
    public static PetVariantMenu create(int id, Inventory inv, ServerPlayer p, PetChoice choice, PetSkin skin) {
        return new PetVariantMenu(id, inv, new SimpleContainer(27), p, skin, choice);
    }

    /** Opens the menu for the player's last pet; the caller has checked it has variants. */
    public static void open(ServerPlayer p, PetChoice choice, PetSkin skin) {
        SimpleContainer container = new SimpleContainer(27);
        p.openMenu(new SimpleMenuProvider((id, inv, pl) -> new PetVariantMenu(id, inv, container, p, skin, choice),
                Component.translatableWithFallback("lumencosmetics.pet.menu", "Pet look: %s", skin.name())));
    }

    private static void fill(Container c, PetSkin skin, PetChoice choice) {
        c.clearContent();
        List<PetVariants.Variant> list = PetVariants.of(skin.entity());
        c.setItem(0, entry("", Component.translatableWithFallback("lumencosmetics.pet.variant.default", "Default"),
                "minecraft:name_tag", choice.variant().isEmpty()));
        for (int i = 0; i < list.size() && i + 1 < c.getContainerSize(); i++) {
            PetVariants.Variant v = list.get(i);
            c.setItem(i + 1, entry(v.id(), Component.translatableWithFallback(PetVariants.langKey(v.id()), v.english()), v.icon(),
                    v.id().equals(choice.variant())));
        }
    }

    private static ItemStack entry(String variantId, Component name, String icon, boolean selected) {
        Item item = BuiltInRegistries.ITEM.getOptional(Identifier.parse(icon)).orElse(Items.PAPER);
        ItemStack s = new ItemStack(item);
        s.set(DataComponents.CUSTOM_NAME, name.copy().withStyle(st -> st.withItalic(false)));
        CompoundTag tag = new CompoundTag();
        tag.putString(KEY, variantId);
        s.set(DataComponents.CUSTOM_DATA, CustomData.of(tag));
        if (selected) {
            s.set(DataComponents.ENCHANTMENT_GLINT_OVERRIDE, true);
            s.set(DataComponents.LORE, new ItemLore(List.of(
                    Component.translatableWithFallback("lumencosmetics.pet.variant.selected", "Selected").withStyle(st -> st.withItalic(false)))));
        }
        return s;
    }

    @Override
    public void clicked(int slot, int button, ContainerInput input, Player player) {
        // nothing in this window can be taken, moved or dragged; only a plain click on an entry does something
        if (player == owner && input == ContainerInput.PICKUP && slot >= 0 && slot < ids.size()) apply(ids.get(slot));
        broadcastFullState();
    }

    private void apply(String variantId) {
        if (variantId.equals(choice.variant())) return;
        PetService.Edit r = PetService.setVariant(owner, choice, variantId);
        if (r == PetService.Edit.OK) {
            choice = choice.withVariant(variantId);
            fill(getContainer(), skin, choice);
            owner.sendSystemMessage(Component.translatableWithFallback("lumencosmetics.pet.variant.set", "Pet look changed."));
        } else {
            owner.closeContainer();
            owner.sendSystemMessage(Component.translatableWithFallback("lumencosmetics.pet.none", "You have no pet. Summon one first."));
        }
    }

    @Override
    public ItemStack quickMoveStack(Player player, int index) {
        return ItemStack.EMPTY;
    }

    @Override
    public boolean canTakeItemForPickAll(ItemStack carried, net.minecraft.world.inventory.Slot slot) {
        return false;
    }
}
