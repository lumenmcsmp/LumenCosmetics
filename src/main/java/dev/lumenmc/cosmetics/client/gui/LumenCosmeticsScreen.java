package dev.lumenmc.cosmetics.client.gui;

import dev.lumenmc.cosmetics.client.ClientConfig;
import dev.lumenmc.cosmetics.client.ClientState;
import dev.lumenmc.cosmetics.client.HatActions;
import dev.lumenmc.cosmetics.client.PresetList;
import dev.lumenmc.cosmetics.net.CatalogPayload.Entry;
import dev.lumenmc.ui.feedback.Toasts;
import dev.lumenmc.ui.layout.Rect;
import dev.lumenmc.ui.layout.Row;
import dev.lumenmc.ui.layout.UiLayout;
import dev.lumenmc.ui.logic.ListModel;
import dev.lumenmc.ui.logic.Paginator;
import dev.lumenmc.ui.logic.Scroller;
import dev.lumenmc.ui.screen.LumenScreen;
import dev.lumenmc.ui.widget.ListView;
import dev.lumenmc.ui.widget.SearchBox;
import dev.lumenmc.ui.widget.TabBar;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import dev.lumenmc.cosmetics.client.PetActions;
import dev.lumenmc.cosmetics.net.PetCatalogPayload;
import dev.lumenmc.cosmetics.pets.PetLogic;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.ItemStack;

import java.util.HashSet;
import java.util.List;

/** One screen for everything: Particles, Hat and Chat tabs. Opened with a key or the inventory. Built with LumenUI. */
public final class LumenCosmeticsScreen extends LumenScreen {
    private static int lastTab;
    private static String lastQuery = "";

    private final Scroller scroller = new Scroller();
    private final Paginator pager = new Paginator();
    private final ListModel<Entry> model = new ListModel<>(e -> e.name() + " " + e.id());
    private int tab = lastTab;
    private ListView<Entry> view;
    private String shownSelected = ClientState.selected();
    private int shownCount = ClientState.presets().size();

    public LumenCosmeticsScreen(net.minecraft.client.gui.screens.Screen parent) {
        super(Component.translatable("lumencosmetics.screen.title"), parent);
    }

    private static Component t(String key, Object... args) {
        return Component.translatable("lumencosmetics.screen." + key, args);
    }

    @Override
    protected void init() {
        UiLayout l = layout();
        int bh = theme().buttonHeight();
        int gap = theme().gap();
        int tabsY = TITLE_Y + font.lineHeight + 6;
        addRenderableWidget(new TabBar(l.left(), tabsY, l.width(), bh,
                List.of(t("tab.particles"), t("tab.hat"), t("tab.pets"), t("tab.name"), t("tab.chat")), tab, i -> {
                    tab = i;
                    lastTab = i;
                    rebuildWidgets();
                }));
        int top = tabsY + bh + gap + 2;
        int footerY = l.footerY();
        List<Rect> foot = Row.weighted(new Rect(l.left(), footerY, l.width(), bh), gap, new int[]{1, 1});
        addRenderableWidget(Button.builder(t("options"), b -> open(OptionsScreen.create(this)))
                .bounds(foot.get(0).x(), foot.get(0).y(), foot.get(0).w(), bh).build());
        addRenderableWidget(Button.builder(Component.translatable("gui.done"), b -> onClose())
                .bounds(foot.get(1).x(), foot.get(1).y(), foot.get(1).w(), bh).build());
        switch (tab) {
            case 0 -> initParticles(l, top, footerY - bh - gap - 2, bh, gap);
            case 1 -> initHat(l, top, bh, gap);
            case 2 -> initPets(l, top, footerY - bh - gap - 2, bh, gap);
            case 3 -> initName(l, top, bh, gap);
            default -> initChat(l, top, bh, gap);
        }
    }

    // ---- Name colour ---------------------------------------------------------------------------------------------

    /** 16 colour buttons and a reset. The server keeps the colour; this only sends /lumen namecolor, like the hat tab. */
    private void initName(UiLayout l, int top, int bh, int gap) {
        var palette = dev.lumenmc.cosmetics.namecolor.NameColors.PALETTE;
        int cols = 4;
        List<Rect> row0 = Row.split(new Rect(l.left(), top + 14, l.width(), bh), cols, gap);
        for (int i = 0; i < palette.size(); i++) {
            var color = palette.get(i);
            Rect cell = row0.get(i % cols);
            int y = top + 14 + (i / cols) * (bh + gap);
            Component label = Component.literal(color.getSerializedName().replace('_', ' ')).withStyle(dev.lumenmc.cosmetics.namecolor.NameColors.style(color));
            addRenderableWidget(Button.builder(label, b -> {
                send("lumen namecolor " + color.getSerializedName());
                if (ClientConfig.get().toasts) Toasts.success(t("toast.namecolor"), label);
            }).bounds(cell.x(), y, cell.w(), bh).build());
        }
        int ry = top + 14 + 4 * (bh + gap);
        addRenderableWidget(Button.builder(t("name.reset"), b -> send("lumen namecolor reset"))
                .bounds(l.left(), ry, l.width(), bh).build());
    }

    // ---- Particles -----------------------------------------------------------------------------------------------

    private void initParticles(UiLayout l, int top, int bottom, int bh, int gap) {
        if (!ClientState.hasCatalog()) return;
        addRenderableWidget(new SearchBox(font, l.left(), top, l.width() - 90 - gap, bh, t("search"), lastQuery, v -> {
            lastQuery = v;
            pager.setPage(0);
            scroller.scrollTo(0);
            refreshItems();
        }));
        addRenderableWidget(Button.builder(t("disable"), b -> {
            send("lumen particles disable");
            ClientConfig.get().lastPreset = "";
            ClientConfig.save();
        }).bounds(l.left() + l.width() - 90, top, 90, bh).build());
        ListView.Config<Entry> cfg = new ListView.Config<>();
        cfg.title = e -> Component.literal(e.name());
        cfg.subtitle = e -> Component.literal(e.id().equals(ClientState.selected()) ? e.id() + "  -  " + t("active").getString() : e.id());
        cfg.idOf = Entry::id;
        cfg.onActivate = this::select;
        cfg.onChanged = this::refreshItems;
        cfg.actions.add(new ListView.RowAction<>(e -> Component.literal(favorites().contains(e.id()) ? "★" : "☆"), 20,
                e -> true, e -> {
                    List<String> fav = ClientConfig.get().favorites;
                    if (!fav.remove(e.id())) fav.add(e.id());
                    ClientConfig.save();
                    refreshItems();
                }));
        cfg.actions.add(new ListView.RowAction<>(e -> t(e.id().equals(ClientState.selected()) ? "active" : "use"), 46,
                e -> !e.id().equals(ClientState.selected()), this::select));
        int listTop = top + bh + gap;
        view = addRenderableWidget(new ListView<>(l.left(), listTop, l.width(), Math.max(24, bottom - listTop), 22, false,
                scroller, pager, model, cfg));
        refreshItems();
    }

    private java.util.Set<String> favorites() {
        return new HashSet<>(ClientConfig.get().favorites);
    }

    private void refreshItems() {
        model.setItems(PresetList.view(ClientState.presets(), favorites(), lastQuery));
        if (view != null) view.refreshRows();
    }

    private void select(Entry e) {
        send("lumen particles set \"" + e.id() + "\"");
        ClientConfig cfg = ClientConfig.get();
        cfg.lastPreset = e.id();
        ClientConfig.save();
        if (cfg.toasts) Toasts.success(t("toast.particle"), Component.literal(e.name()));
    }

    private void send(String command) {
        if (minecraft.player != null) minecraft.player.connection.sendCommand(command);
    }

    // ---- Hat -----------------------------------------------------------------------------------------------------

    private void initHat(UiLayout l, int top, int bh, int gap) {
        int y = top + 44;
        List<Rect> cells = Row.weighted(new Rect(l.left(), y, l.width(), bh), gap, new int[]{1, 1});
        addRenderableWidget(Button.builder(t("hat.wear"), b -> HatActions.wear(minecraft))
                .bounds(cells.get(0).x(), cells.get(0).y(), cells.get(0).w(), bh).build());
        addRenderableWidget(Button.builder(t("hat.remove"), b -> HatActions.remove(minecraft))
                .bounds(cells.get(1).x(), cells.get(1).y(), cells.get(1).w(), bh).build());
    }

    // ---- Pets ----------------------------------------------------------------------------------------------------------------

    private static String petSkin = "";
    private static String petName = "";
    /** Variant picked in this screen per skin id ("" = the skin's own look); starts from the pet that is out. */
    private static final java.util.Map<String, String> PET_VARIANT = new java.util.HashMap<>();
    private ListView<PetCatalogPayload.Skin> petView;
    private final Scroller petScroller = new Scroller();
    private final Paginator petPager = new Paginator();
    private final ListModel<PetCatalogPayload.Skin> petModel = new ListModel<>(e -> e.name() + " " + e.id());
    private String shownPets = petsKey();

    private static String petsKey() {
        PetCatalogPayload c = ClientState.pets();
        return c == null ? "" : c.skins().size() + ":" + c.active();
    }

    private void initPets(UiLayout l, int top, int bottom, int bh, int gap) {
        PetCatalogPayload cat = ClientState.pets();
        if (cat == null || cat.skins().isEmpty()) return;
        if (petSkin.isEmpty() || cat.skins().stream().noneMatch(s -> s.id().equals(petSkin))) petSkin = cat.skins().get(0).id();
        EditBox name = new EditBox(font, l.left(), top, l.width(), bh, t("pets.name"));
        name.setMaxLength(PetLogic.MAX_NAME);
        name.setHint(t("pets.name"));
        name.setValue(petName);
        name.setResponder(v -> {
            petName = v;
            name.setTextColor(petName.isBlank() || PetLogic.checkName(petName).status() == PetLogic.NameStatus.OK ? 0xFFE0E0E0 : 0xFFFF5555);
        });
        name.setTextColor(petName.isBlank() || PetLogic.checkName(petName).status() == PetLogic.NameStatus.OK ? 0xFFE0E0E0 : 0xFFFF5555);
        addRenderableWidget(name);
        int btnY = top + bh + gap;
        List<Rect> cells = Row.weighted(new Rect(l.left(), btnY, l.width(), bh), gap, new int[]{1, 1});
        addRenderableWidget(Button.builder(t("pets.summon"), b -> {
            if (!petName.isBlank() && PetLogic.checkName(petName).status() != PetLogic.NameStatus.OK) {
                if (minecraft.player != null) minecraft.player.sendSystemMessage(t("pets.bad_name"));
                return;   // the server would refuse it too: say why instead of sending
            }
            PetActions.summon(petSkin, PetLogic.checkName(petName).name(), variantOf(petSkin));
            if (ClientConfig.get().toasts) Toasts.success(t("toast.pet"), Component.literal(skinName(cat, petSkin)));
        }).bounds(cells.get(0).x(), cells.get(0).y(), cells.get(0).w(), bh).build());
        addRenderableWidget(Button.builder(t("pets.dismiss"), b -> PetActions.dismiss())
                .bounds(cells.get(1).x(), cells.get(1).y(), cells.get(1).w(), bh).build());
        ListView.Config<PetCatalogPayload.Skin> cfg = new ListView.Config<>();
        cfg.title = e -> Component.literal(e.name());
        cfg.subtitle = e -> {
            String v = variantOf(e.id());
            String look = ClientState.variantsOf(e.id()).isEmpty() ? "" : "  -  " + variantLabel(e.entity(), v).getString();
            return Component.literal(e.entity() + look + (e.id().equals(petSkin) ? "  -  " + t("pets.selected").getString() : ""));
        };
        cfg.actions.add(new ListView.RowAction<>(e -> Component.literal("\u25C0"), 20,
                e -> !ClientState.variantsOf(e.id()).isEmpty(), e -> cycleVariant(e, -1)));
        cfg.actions.add(new ListView.RowAction<>(e -> Component.literal("\u25B6"), 20,
                e -> !ClientState.variantsOf(e.id()).isEmpty(), e -> cycleVariant(e, 1)));
        cfg.idOf = PetCatalogPayload.Skin::id;
        cfg.onActivate = e -> {
            petSkin = e.id();
            rebuildWidgets();
        };
        cfg.onChanged = () -> { };
        int listTop = btnY + bh + gap;
        petModel.setItems(cat.skins());
        petView = addRenderableWidget(new ListView<>(l.left(), listTop, l.width(), Math.max(24, bottom - listTop - 12), 22, false,
                petScroller, petPager, petModel, cfg));
    }

    private static String variantOf(String skin) {
        return PET_VARIANT.computeIfAbsent(skin, ClientState::activeVariant);
    }

    private void cycleVariant(PetCatalogPayload.Skin skin, int step) {
        List<String> all = new java.util.ArrayList<>();
        all.add("");
        all.addAll(ClientState.variantsOf(skin.id()));
        PET_VARIANT.put(skin.id(), all.get(PetLogic.cycle(all.indexOf(variantOf(skin.id())), step, all.size())));
        petSkin = skin.id();
        if (petView != null) petView.refreshRows();
    }

    private static Component variantLabel(String entity, String variant) {
        if (variant.isEmpty()) return t("pets.default_look");
        var known = dev.lumenmc.cosmetics.pets.PetVariants.find(entity, variant);
        return Component.translatableWithFallback(dev.lumenmc.cosmetics.pets.PetVariants.langKey(variant), known == null ? variant : known.english());
    }

    private static String skinName(PetCatalogPayload cat, String id) {
        return cat.skins().stream().filter(s -> s.id().equals(id)).map(PetCatalogPayload.Skin::name).findFirst().orElse(id);
    }

    // ---- Chat ----------------------------------------------------------------------------------------------------

    private void initChat(UiLayout l, int top, int bh, int gap) {
        ClientConfig c = ClientConfig.get();
        int y = top;
        y = toggle(l, y, bh, gap, "chat.send", c.sendTyping, v -> c.sendTyping = v);
        y = toggle(l, y, bh, gap, "chat.list", c.showTypingList, v -> c.showTypingList = v);
        toggle(l, y, bh, gap, "chat.bubble", c.showBubble, v -> c.showBubble = v);
    }

    private int toggle(UiLayout l, int y, int bh, int gap, String key, boolean value, java.util.function.Consumer<Boolean> set) {
        addRenderableWidget(Button.builder(t(key).copy().append(": ").append(t(value ? "on" : "off")), b -> {
            set.accept(!value);
            ClientConfig.save();
            rebuildWidgets();
        }).bounds(l.left(), y, l.width(), bh).build());
        return y + bh + gap;
    }

    // ---- Drawing / refresh ----------------------------------------------------------------------------------------

    @Override
    public void tick() {
        // the server answers /lumen particles set asynchronously: redraw when the catalog or the active preset changes
        if (!ClientState.selected().equals(shownSelected) || ClientState.presets().size() != shownCount) {
            shownSelected = ClientState.selected();
            shownCount = ClientState.presets().size();
            if (tab == 0) rebuildWidgets();
        }
        if (!petsKey().equals(shownPets)) {
            shownPets = petsKey();
            if (tab == 2) rebuildWidgets();
        }
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor g, int mouseX, int mouseY, float partial) {
        super.extractRenderState(g, mouseX, mouseY, partial);
        UiLayout l = layout();
        int top = TITLE_Y + font.lineHeight + 6 + theme().buttonHeight() + theme().gap() + 2;
        int cx = this.width / 2;
        if (tab == 0 && !ClientState.hasCatalog()) {
            g.centeredText(font, t("no_catalog"), cx, top + 20, palette().textMuted());
            g.centeredText(font, t("no_catalog2"), cx, top + 34, palette().textDim());
        } else if (tab == 0 && ClientState.presets().isEmpty()) {
            g.centeredText(font, t("empty"), cx, top + 40, palette().textMuted());
        } else if (tab == 1 && minecraft.player != null) {
            ItemStack head = minecraft.player.getItemBySlot(EquipmentSlot.HEAD);
            g.item(head, l.left() + 4, top + 4);
            g.text(font, head.isEmpty() ? t("hat.none") : head.getHoverName(), l.left() + 28, top + 8, palette().text());
            if (HatActions.headBound(minecraft)) g.text(font, t("hat.bound"), l.left() + 28, top + 20, palette().warning());
            g.centeredText(font, t("hat.help"), cx, top + 76, palette().textMuted());
        } else if (tab == 2) {
            PetCatalogPayload cat = ClientState.pets();
            if (cat == null) {
                g.centeredText(font, t("pets.no_catalog"), cx, top + 20, palette().textMuted());
            } else if (cat.skins().isEmpty()) {
                g.centeredText(font, t("pets.empty"), cx, top + 20, palette().textMuted());
            } else {
                String active = cat.active().isEmpty() ? t("pets.none").getString()
                        : String.join(", ", cat.active().stream().map(a -> a.name().isEmpty() ? skinName(cat, a.skin()) : a.name() + " (" + skinName(cat, a.skin()) + ")").toList());
                g.centeredText(font, t("pets.active", active, cat.max()), cx, layout().footerY() - theme().buttonHeight() - theme().gap() - 12, palette().textMuted());
            }
        } else if (tab == 3) {
            g.centeredText(font, t("name.help"), cx, top + 2, palette().textMuted());
        } else if (tab == 4) {
            g.centeredText(font, t("chat.help"), cx, top + 3 * (theme().buttonHeight() + theme().gap()) + 8, palette().textMuted());
        }
    }
}
